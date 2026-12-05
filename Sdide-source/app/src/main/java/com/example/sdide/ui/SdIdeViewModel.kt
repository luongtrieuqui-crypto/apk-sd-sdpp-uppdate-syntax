package com.example.sdide.ui

import android.app.Application
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.sdide.data.IdePreferences
import com.example.sdide.data.ProjectRepository
import com.example.sdide.data.SampleProject
import com.example.sdide.engine.DebugCommand
import com.example.sdide.engine.DebugController
import com.example.sdide.engine.DebugSnapshot
import com.example.sdide.engine.DiagnosticSeverity
import com.example.sdide.engine.DrawRectCmd
import com.example.sdide.engine.SdDiagnostic
import com.example.sdide.engine.SdIdeEngine
import com.example.sdide.engine.SdMAssembler
import com.example.sdide.engine.SdMRuntimeException
import com.example.sdide.engine.SdMVirtualMachine
import com.example.sdide.engine.SdMEAssembler
import com.example.sdide.engine.SdMERuntimeException
import com.example.sdide.engine.SdMEVirtualMachine
import com.example.sdide.engine.SdMachineTarget
import com.example.sdide.engine.SdRegisterNames
import com.example.sdide.engine.StdinProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.LinkedBlockingQueue
import java.io.IOException

enum class WorkbenchTab {
  CONSOLE, PROBLEMS, DEBUGGER, STDIN, DRAW
}

data class ReplaceCurrentResult(
  val replaced: Boolean,
  val nextMatchFound: Boolean,
)

data class IdeUiState(
  val projectName: String = "Sd IDE",
  val entryFile: String = "xin_chao.sd",
  val activeFile: String = "xin_chao.sd",
  val files: Map<String, String> = emptyMap(),
  val editorValue: TextFieldValue = TextFieldValue(""),
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val diagnostics: List<SdDiagnostic> = emptyList(),
  val breakpoints: Set<Int> = emptySet(),
  val stdinText: String = "",
  val isRunning: Boolean = false,
  val isPausedInDebug: Boolean = false,
  val debugLine: Int? = null,
  val waitingForStdinPrompt: String? = null,
  val consoleOutput: String = "Sẵn sàng. Nhấn Chạy (▶) hoặc Gỡ lỗi (🐞) để thực thi mã Sd / Sd++.\n",
  val lastExitCode: Long? = null,
  val lastRunSucceeded: Boolean? = null,
  val debugSnapshot: DebugSnapshot? = null,
  val cSourceCode: String? = null,
  val cExportIssue: String? = null,
  val foreignSources: Map<String, String> = emptyMap(),
  val drawCommands: List<DrawRectCmd> = emptyList(),
  val activeTab: WorkbenchTab = WorkbenchTab.CONSOLE,
  val scrollToLineRequest: Pair<Int, Long>? = null,
  val preferences: IdePreferences = IdePreferences(),
  val showCViewer: Boolean = false,
  val showCurriculumSheet: Boolean = false,
  val nativeIrCode: String? = null,
  val nativeWordCode: String? = null,
  val machineCodeOutput: String? = null,
  val machineCodeError: String? = null,
  val workspaceOperationBusy: Boolean = false,
  val workspaceStatusMessage: String? = null,
)

class SdIdeViewModel(application: Application) : AndroidViewModel(application) {
  private val repo = ProjectRepository(application)

  private val _uiState = MutableStateFlow(IdeUiState())
  val uiState: StateFlow<IdeUiState> = _uiState.asStateFlow()

  private val undoStacks = HashMap<String, ArrayDeque<TextFieldValue>>()
  private val redoStacks = HashMap<String, ArrayDeque<TextFieldValue>>()
  private var liveCheckJob: Job? = null
  private var runJob: Job? = null
  private var activeDebugController: DebugController? = null
  private var activeInteractiveStdinQueue: LinkedBlockingQueue<String>? = null

  init {
    val ws = repo.loadOrSeedWorkspace()
    val initialText = ws.files[ws.entryFile] ?: ""
    _uiState.update {
      it.copy(
        projectName = ws.projectName,
        entryFile = ws.entryFile,
        activeFile = ws.entryFile,
        files = ws.files,
        editorValue = TextFieldValue(initialText),
      )
    }
    runStaticCheck()

    viewModelScope.launch {
      repo.preferencesFlow.collect { prefs ->
        _uiState.update { it.copy(preferences = prefs) }
      }
    }
  }

  fun onEditorValueChange(newValue: TextFieldValue) {
    val current = _uiState.value
    val file = current.activeFile
    val oldText = current.editorValue.text

    if (newValue.text != oldText) {
      val undo = undoStacks.getOrPut(file) { ArrayDeque() }
      undo.addLast(current.editorValue)
      if (undo.size > 60) undo.removeFirst()
      redoStacks.getOrPut(file) { ArrayDeque() }.clear()

      val updatedFiles = current.files.toMutableMap()
      updatedFiles[file] = newValue.text
      _uiState.update {
        it.copy(
          files = updatedFiles,
          editorValue = newValue,
          canUndo = undo.isNotEmpty(),
          canRedo = false,
        )
      }
      repo.saveFile(file, newValue.text)
      scheduleLiveCheck()
    } else {
      _uiState.update { it.copy(editorValue = newValue) }
    }
  }

  fun undo() {
    val file = _uiState.value.activeFile
    val undo = undoStacks[file] ?: return
    if (undo.isEmpty()) return
    val redo = redoStacks.getOrPut(file) { ArrayDeque() }
    redo.addLast(_uiState.value.editorValue)
    val prev = undo.removeLast()
    applyHistoryValue(file, prev, undo.isNotEmpty(), redo.isNotEmpty())
  }

  fun redo() {
    val file = _uiState.value.activeFile
    val redo = redoStacks[file] ?: return
    if (redo.isEmpty()) return
    val undo = undoStacks.getOrPut(file) { ArrayDeque() }
    undo.addLast(_uiState.value.editorValue)
    val next = redo.removeLast()
    applyHistoryValue(file, next, undo.isNotEmpty(), redo.isNotEmpty())
  }

  private fun applyHistoryValue(file: String, tfv: TextFieldValue, canUndo: Boolean, canRedo: Boolean) {
    val updatedFiles = _uiState.value.files.toMutableMap()
    updatedFiles[file] = tfv.text
    _uiState.update {
      it.copy(
        files = updatedFiles,
        editorValue = tfv,
        canUndo = canUndo,
        canRedo = canRedo,
      )
    }
    repo.saveFile(file, tfv.text)
    scheduleLiveCheck()
  }

  fun insertSnippet(snippet: SymbolSnippet) {
    onEditorValueChange(insertSymbolIntoTextField(_uiState.value.editorValue, snippet))
  }

  fun insertCustomRegisterAtCursor(name: String, initialValue: String): String? {
    val registerName = name.trim()
    val value = initialValue.trim()
    if (!SdRegisterNames.isValid(registerName) || registerName in SdRegisterNames.builtIns) {
      return "Dùng tên dạng name_xN (ví dụ work_x1) hoặc 0Tenx (ví dụ 0Workx)."
    }
    if (value.isBlank()) return "Hãy nhập giá trị khởi tạo."

    val editor = _uiState.value.editorValue
    val start = editor.selection.min
    val end = editor.selection.max
    val prefix = if (start > 0 && editor.text[start - 1] != '\n') "\n" else ""
    val suffix = if (end < editor.text.length && editor.text[end] != '\n') "\n" else ""
    val statement = "#{ #sdbin: $registerName[$value] #}#"
    val insertion = "$prefix$statement$suffix"
    val updated = editor.text.replaceRange(start, end, insertion)
    onEditorValueChange(TextFieldValue(updated, TextRange(start + prefix.length + statement.length)))
    return null
  }

  fun switchFile(fileName: String) {
    val st = _uiState.value
    if (fileName !in st.files) return
    val content = st.files[fileName] ?: ""
    val canUndo = undoStacks[fileName]?.isNotEmpty() == true
    val canRedo = redoStacks[fileName]?.isNotEmpty() == true
    _uiState.update {
      it.copy(
        activeFile = fileName,
        editorValue = TextFieldValue(content),
        canUndo = canUndo,
        canRedo = canRedo,
      )
    }
    runStaticCheck()
  }

  fun createNewFile(rawName: String) {
    val clean = rawName.trim()
    if (clean.isEmpty()) return
    val finalName = if (
      clean.endsWith(".sd", ignoreCase = true) ||
      clean.endsWith(".sdpp", ignoreCase = true) ||
      clean.endsWith(".sdall", ignoreCase = true) ||
      clean.endsWith(".sdm", ignoreCase = true) ||
      clean.endsWith(".sdme", ignoreCase = true)
    ) {
      clean
    } else {
      "$clean.sd"
    }
    val st = _uiState.value
    if (finalName in st.files) {
      switchFile(finalName)
      return
    }
    val template = when {
      finalName.endsWith(".sdpp") -> "ssta {\n    imp*ioprt.$\n    ids.pri: \"Xin chao Sd++!\" $\n    ref*0 $:\n} ##\n"
      finalName.endsWith(".sdall") -> "start ssta {\n    imp*ioprt.$\n    ids.pri: \"Ngan 1\" $\n} ##\n;\non imp*ioprt.ed\nsta(main){\n    iid: sta(pri) => \"Ngan 2\" ed\n    iid: ref* 0 ed\n}\n"
      finalName.endsWith(".sdm", ignoreCase = true) -> "sta main\n*m\nmv r1,55\npt r1\nhl\n:&\ned\n"
      finalName.endsWith(".sdme", ignoreCase = true) -> "sta main\n*m\nmv r1,55\npt r1\nhl\n:&\ned\n"
      else -> "\\\\ Thu vien / tep moi: $finalName \\\\\n"
    }
    val updated = st.files.toMutableMap()
    updated[finalName] = template
    repo.saveFile(finalName, template)
    _uiState.update {
      it.copy(
        files = updated,
        activeFile = finalName,
        editorValue = TextFieldValue(template),
        canUndo = false,
        canRedo = false,
      )
    }
    scheduleLiveCheck()
  }

  fun deleteFile(fileName: String) {
    val st = _uiState.value
    if (st.files.size <= 1 || fileName !in st.files) return
    val updated = st.files.toMutableMap()
    updated.remove(fileName)
    repo.deleteFile(fileName)
    val nextActive = if (st.activeFile == fileName) updated.keys.first() else st.activeFile
    val nextEntry = if (st.entryFile == fileName) updated.keys.first() else st.entryFile
    if (nextEntry != st.entryFile) repo.setEntryFile(nextEntry)
    _uiState.update {
      it.copy(
        files = updated,
        activeFile = nextActive,
        entryFile = nextEntry,
        editorValue = TextFieldValue(updated[nextActive] ?: ""),
      )
    }
    runStaticCheck()
  }

  fun setEntryFile(fileName: String) {
    if (fileName !in _uiState.value.files) return
    repo.setEntryFile(fileName)
    _uiState.update { it.copy(entryFile = fileName) }
    runStaticCheck()
  }

  fun loadSampleProject(sample: SampleProject) {
    stopExecution()
    undoStacks.clear()
    redoStacks.clear()
    val ws = repo.saveSampleAsWorkspace(sample)
    val content = ws.files[ws.entryFile] ?: ""
    _uiState.update {
      it.copy(
        projectName = ws.projectName,
        entryFile = ws.entryFile,
        activeFile = ws.entryFile,
        files = ws.files,
        editorValue = TextFieldValue(content),
        canUndo = false,
        canRedo = false,
        breakpoints = emptySet(),
        stdinText = sample.defaultStdin,
        consoleOutput = "Đã tải mẫu: ${sample.title} (${sample.chapter}). Nhấn ▶ Chạy để xem kết quả.\n",
        lastExitCode = null,
        lastRunSucceeded = null,
        debugSnapshot = null,
        drawCommands = emptyList(),
        showCurriculumSheet = false,
      )
    }
    runStaticCheck()
  }

  fun toggleBreakpoint(line: Int) {
    _uiState.update { st ->
      val next = if (line in st.breakpoints) st.breakpoints - line else st.breakpoints + line
      activeDebugController?.breakpoints = next
      st.copy(breakpoints = next)
    }
  }

  fun updateStdinText(text: String) {
    _uiState.update { it.copy(stdinText = text) }
  }

  fun selectTab(tab: WorkbenchTab) {
    _uiState.update { it.copy(activeTab = tab) }
  }

  fun setCurriculumSheetVisible(visible: Boolean) {
    _uiState.update { it.copy(showCurriculumSheet = visible) }
  }

  fun setCViewerVisible(visible: Boolean) {
    if (visible) runStaticCheck()
    _uiState.update { it.copy(showCViewer = visible) }
  }

  fun toggleTheme() {
    val next = !_uiState.value.preferences.darkTheme
    viewModelScope.launch { repo.setDarkTheme(next) }
  }

  fun adjustFontSize(delta: Int) {
    val next = (_uiState.value.preferences.fontSizeSp + delta).coerceIn(11, 22)
    viewModelScope.launch { repo.setFontSize(next) }
  }

  fun jumpToProblem(diag: SdDiagnostic) {
    val targetFile = diag.fileName
    if (targetFile != null && targetFile in _uiState.value.files && targetFile != _uiState.value.activeFile) {
      switchFile(targetFile)
    }
    val text = _uiState.value.editorValue.text
    val offset = lineColToOffset(text, diag.line, diag.col)
    _uiState.update {
      it.copy(
        editorValue = it.editorValue.copy(selection = TextRange(offset)),
        scrollToLineRequest = diag.line to System.nanoTime(),
      )
    }
  }

  fun findNext(query: String, caseSensitive: Boolean): Boolean {
    val value = _uiState.value.editorValue
    val match = SdEditorSearch.findNext(value.text, query, value.selection.max, caseSensitive) ?: return false
    val line = value.text.substring(0, match.start).count { it == '\n' } + 1
    _uiState.update {
      it.copy(
        editorValue = value.copy(selection = match),
        scrollToLineRequest = line to System.nanoTime(),
      )
    }
    return true
  }

  fun replaceCurrentOrFind(query: String, replacement: String, caseSensitive: Boolean): ReplaceCurrentResult {
    if (query.isEmpty()) return ReplaceCurrentResult(replaced = false, nextMatchFound = false)
    val current = _uiState.value.editorValue
    val selectedStart = current.selection.min
    val selectedEnd = current.selection.max
    val selectedText = current.text.substring(selectedStart, selectedEnd)
    val isSelectedMatch = if (caseSensitive) {
      selectedStart != selectedEnd && selectedText == query
    } else {
      selectedStart != selectedEnd && selectedText.equals(query, ignoreCase = true)
    }
    if (!isSelectedMatch) {
      return ReplaceCurrentResult(replaced = false, nextMatchFound = findNext(query, caseSensitive))
    }

    val replacedText = current.text.replaceRange(selectedStart, selectedEnd, replacement)
    val cursor = selectedStart + replacement.length
    onEditorValueChange(
      TextFieldValue(
        text = replacedText,
        selection = TextRange(cursor),
      )
    )
    return ReplaceCurrentResult(replaced = true, nextMatchFound = findNext(query, caseSensitive))
  }

  fun replaceAll(query: String, replacement: String, caseSensitive: Boolean): Int {
    val current = _uiState.value.editorValue
    val result = SdEditorSearch.replaceAll(current.text, query, replacement, caseSensitive)
    if (result.replacementCount > 0) {
      onEditorValueChange(
        TextFieldValue(
          text = result.text,
          selection = TextRange(result.text.length),
        )
      )
    }
    return result.replacementCount
  }

  fun jumpToLine(requestedLine: Int): Boolean {
    val text = _uiState.value.editorValue.text
    val lineCount = text.count { it == '\n' } + 1
    if (requestedLine !in 1..lineCount) return false
    val offset = lineColToOffset(text, requestedLine, 1)
    _uiState.update {
      it.copy(
        editorValue = it.editorValue.copy(selection = TextRange(offset)),
        scrollToLineRequest = requestedLine to System.nanoTime(),
      )
    }
    return true
  }

  private fun lineColToOffset(text: String, targetLine: Int, targetCol: Int): Int {
    var line = 1
    var col = 1
    for (i in text.indices) {
      if (line == targetLine && col >= targetCol) return i
      if (text[i] == '\n') {
        if (line == targetLine) return i
        line++
        col = 1
      } else {
        col++
      }
    }
    return text.length
  }

  private fun scheduleLiveCheck() {
    liveCheckJob?.cancel()
    liveCheckJob = viewModelScope.launch {
      delay(300)
      runStaticCheck()
    }
  }

  fun runStaticCheck() {
    val st = _uiState.value
    val machineFile = listOf(st.activeFile, st.entryFile).firstOrNull {
      it.endsWith(".sdm", ignoreCase = true) || it.endsWith(".sdme", ignoreCase = true)
    }
    val checkFile = machineFile ?: st.entryFile
    val isMachineFile = machineFile != null
    if (isMachineFile) {
      val source = st.files[checkFile].orEmpty()
      val error = if (checkFile.endsWith(".sdme", ignoreCase = true)) {
        SdMEAssembler.assemble(source).error
      } else {
        SdMAssembler.assemble(source).error
      }
      val match = error?.let { Regex("""^Dòng (\d+): (.*)$""").matchEntire(it) }
      val diagnostics = error?.let {
        listOf(
          SdDiagnostic(
            code = "E601",
            phase = 2,
            line = match?.groupValues?.get(1)?.toIntOrNull() ?: 1,
            col = 1,
            fileName = checkFile,
            message = match?.groupValues?.get(2) ?: it,
          )
        )
      }.orEmpty()
      _uiState.update {
        it.copy(
          diagnostics = diagnostics,
          cSourceCode = null,
          cExportIssue = null,
          foreignSources = emptyMap(),
        )
      }
      return
    }
    val res = SdIdeEngine.compileAndCheck(st.entryFile, st.files)
    _uiState.update {
      it.copy(
        diagnostics = res.diagnostics,
        cSourceCode = res.cSourceCode,
        cExportIssue = res.cExportIssue,
        foreignSources = res.foreignSources,
      )
    }
  }

  fun compileNativeModule() {
    val st = _uiState.value
    val result = SdIdeEngine.compileNative(st.entryFile, st.files)
    _uiState.update {
      it.copy(
        diagnostics = result.second,
        nativeIrCode = result.first?.disassemble(),
        nativeWordCode = result.first?.wordCode(),
      )
    }
  }

  fun compileMachineCode(target: SdMachineTarget) {
    val st = _uiState.value
    val (result, diagnostics) = SdIdeEngine.compileMachineCode(st.entryFile, st.files, target)
    _uiState.update {
      it.copy(
        diagnostics = diagnostics,
        machineCodeOutput = result?.module?.hexDump(),
        machineCodeError = when {
          result == null -> diagnostics
            .filter { diagnostic -> diagnostic.severity == DiagnosticSeverity.ERROR }
            .joinToString("\n") { diagnostic -> diagnostic.format() }
            .ifBlank { "Không thể biên dịch mã máy." }
          else -> result.error
        },
      )
    }
  }

  fun exportProject(uri: Uri) {
    _uiState.update { it.copy(workspaceOperationBusy = true, workspaceStatusMessage = null) }
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val output = getApplication<Application>().contentResolver.openOutputStream(uri)
          ?: throw IOException("Không mở được tệp ZIP để ghi.")
        output.use(repo::exportProject)
        _uiState.update {
          it.copy(workspaceOperationBusy = false, workspaceStatusMessage = "Đã xuất dự án Sd IDE thành công.")
        }
      } catch (error: IOException) {
        _uiState.update {
          it.copy(workspaceOperationBusy = false, workspaceStatusMessage = "Xuất dự án thất bại: ${error.message}")
        }
      } catch (error: SecurityException) {
        _uiState.update {
          it.copy(workspaceOperationBusy = false, workspaceStatusMessage = "Không có quyền ghi tệp: ${error.message}")
        }
      } catch (error: IllegalArgumentException) {
        _uiState.update {
          it.copy(workspaceOperationBusy = false, workspaceStatusMessage = "Không thể xuất dự án: ${error.message}")
        }
      }
    }
  }

  fun importProject(uri: Uri) {
    stopExecution()
    _uiState.update { it.copy(workspaceOperationBusy = true, workspaceStatusMessage = null) }
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val input = getApplication<Application>().contentResolver.openInputStream(uri)
          ?: throw IOException("Không mở được tệp ZIP để đọc.")
        val workspace = input.use(repo::importProject)
        withContext(Dispatchers.Main.immediate) {
          undoStacks.clear()
          redoStacks.clear()
          _uiState.update {
            it.copy(
              projectName = workspace.projectName,
              entryFile = workspace.entryFile,
              activeFile = workspace.entryFile,
              files = workspace.files,
              editorValue = TextFieldValue(workspace.files[workspace.entryFile].orEmpty()),
              canUndo = false,
              canRedo = false,
              breakpoints = emptySet(),
              consoleOutput = "Đã nhập dự án ${workspace.projectName}.\n",
              lastExitCode = null,
              lastRunSucceeded = null,
              debugSnapshot = null,
              drawCommands = emptyList(),
              workspaceOperationBusy = false,
              workspaceStatusMessage = workspace.statusMessage ?: "Đã nhập dự án ${workspace.projectName}.",
            )
          }
          runStaticCheck()
        }
      } catch (error: IOException) {
        _uiState.update {
          it.copy(workspaceOperationBusy = false, workspaceStatusMessage = "Nhập dự án thất bại: ${error.message}")
        }
      } catch (error: IllegalArgumentException) {
        _uiState.update {
          it.copy(workspaceOperationBusy = false, workspaceStatusMessage = "Tệp dự án không hợp lệ: ${error.message}")
        }
      } catch (error: SecurityException) {
        _uiState.update {
          it.copy(workspaceOperationBusy = false, workspaceStatusMessage = "Không có quyền đọc tệp: ${error.message}")
        }
      }
    }
  }

  fun dismissWorkspaceStatus() {
    _uiState.update { it.copy(workspaceStatusMessage = null) }
  }

  fun runProgram(startInDebugStep: Boolean = false) {
    if (_uiState.value.isRunning) {
      stopExecution()
    }
    val st = _uiState.value
    val activeMachineFile = st.activeFile.takeIf {
      it.endsWith(".sdm", ignoreCase = true) || it.endsWith(".sdme", ignoreCase = true)
    }
    val entryFile = activeMachineFile ?: st.entryFile
    val projectFilesSnapshot = HashMap(st.files)
    if (entryFile.endsWith(".sdm", ignoreCase = true) || entryFile.endsWith(".sdme", ignoreCase = true)) {
      runMachineProgram(entryFile, projectFilesSnapshot, startInDebugStep)
      return
    }
    val initialStdinLines = st.stdinText
      .split('\n')
      .map { it.trimEnd('\r') }
      .dropLastWhile { it.isEmpty() }

    val stdinQueue = LinkedBlockingQueue<String>(initialStdinLines.ifEmpty { emptyList() })
    activeInteractiveStdinQueue = stdinQueue

    val stdinProvider = object : StdinProvider {
      override fun readNextLine(promptHint: String): String? {
        val prefilled = stdinQueue.poll()
        if (prefilled != null) return prefilled
        // Pause and wait interactively from user UI
        _uiState.update {
          it.copy(
            waitingForStdinPrompt = promptHint,
            activeTab = WorkbenchTab.CONSOLE,
          )
        }
        return try {
          val line = stdinQueue.take()
          _uiState.update { it.copy(waitingForStdinPrompt = null) }
          line
        } catch (_: InterruptedException) {
          _uiState.update { it.copy(waitingForStdinPrompt = null) }
          null
        }
      }
    }

    val controller = DebugController(
      initialStepMode = startInDebugStep,
      breakpoints = st.breakpoints,
      onPausedCallback = { snap ->
        _uiState.update {
          it.copy(
            isPausedInDebug = true,
            debugLine = snap.line,
            debugSnapshot = snap,
            activeTab = WorkbenchTab.DEBUGGER,
          )
        }
      },
      onOutputCallback = { chunk ->
        _uiState.update {
          it.copy(consoleOutput = it.consoleOutput + chunk)
        }
      },
    )
    activeDebugController = controller

    _uiState.update {
      it.copy(
        isRunning = true,
        isPausedInDebug = false,
        debugLine = null,
        waitingForStdinPrompt = null,
        consoleOutput = "",
        lastExitCode = null,
        lastRunSucceeded = null,
        drawCommands = emptyList(),
        activeTab = if (startInDebugStep) WorkbenchTab.DEBUGGER else WorkbenchTab.CONSOLE,
      )
    }

    runJob = viewModelScope.launch(Dispatchers.IO) {
      val result = SdIdeEngine.runProgram(
        mainFileName = entryFile,
        projectFiles = projectFilesSnapshot,
        stdinProvider = stdinProvider,
        fileBridge = repo.createFileBridge(),
        debugController = controller,
      )

      val errorLogs = result.diagnostics
        .filter { it.severity == DiagnosticSeverity.ERROR }
        .joinToString("\n") { it.format() }

      val finalConsole = buildString {
        append(result.output)
        if (errorLogs.isNotEmpty()) {
          if (isNotEmpty() && !endsWith('\n')) append('\n')
          append(errorLogs).append('\n')
        }
        if (result.terminatedByUser) {
          append("[Đã dừng thực thi bởi người dùng]\n")
        }
      }

      val nextTab = when {
        !result.success && result.diagnostics.any { it.severity == DiagnosticSeverity.ERROR } -> WorkbenchTab.PROBLEMS
        result.drawCommands.isNotEmpty() -> WorkbenchTab.DRAW
        else -> _uiState.value.activeTab
      }

      _uiState.update {
        it.copy(
          isRunning = false,
          isPausedInDebug = false,
          debugLine = null,
          waitingForStdinPrompt = null,
          diagnostics = result.diagnostics,
          consoleOutput = finalConsole,
          lastExitCode = if (result.success) result.exitCode else null,
          lastRunSucceeded = result.success,
          debugSnapshot = result.finalSnapshot ?: it.debugSnapshot,
          cSourceCode = result.cSourceCode,
          cExportIssue = result.cExportIssue,
          foreignSources = result.foreignSources,
          drawCommands = result.drawCommands,
          activeTab = nextTab,
        )
      }
      if (activeInteractiveStdinQueue === stdinQueue) {
        activeInteractiveStdinQueue = null
      }
    }
  }

  private fun runMachineProgram(
    entryFile: String,
    projectFiles: Map<String, String>,
    requestedDebugStep: Boolean,
  ) {
    val source = projectFiles[entryFile].orEmpty()
    _uiState.update {
      it.copy(
        isRunning = true,
        isPausedInDebug = false,
        debugLine = null,
        waitingForStdinPrompt = null,
        consoleOutput = "",
        lastExitCode = null,
        lastRunSucceeded = null,
        debugSnapshot = null,
        drawCommands = emptyList(),
        activeTab = WorkbenchTab.CONSOLE,
      )
    }
    runJob = viewModelScope.launch(Dispatchers.IO) {
      val isSdme = entryFile.endsWith(".sdme", ignoreCase = true)
      val report = if (isSdme) {
        val assembly = SdMEAssembler.assemble(source)
        val program = assembly.program
        if (program == null) {
          MachineRunReport(assembly.error ?: "Không hợp dịch được chương trình SdM-E.", false)
        } else {
          try {
            val result = SdMEVirtualMachine.run(program)
            MachineRunReport(
              buildString {
                if (requestedDebugStep) appendLine("Chế độ chạy từng bước chưa áp dụng cho SdM-E.")
                appendLine("Kết quả pt: ${result.output.joinToString(", ").ifEmpty { "(không có)" }}")
                appendLine("Lệnh: ${result.steps} • Chu kỳ mô phỏng: ${result.cycles} • PC: ${result.pc}")
                appendLine("Thanh ghi: ${result.registers.mapIndexed { i, value -> "r$i=$value" }.joinToString("  ")}")
                if (program.symbols.isNotEmpty()) {
                  appendLine("Nhãn: ${program.symbols.entries.sortedBy { it.value }.joinToString(", ") { "${it.key}=${it.value}" }}")
                }
                appendLine()
                append("Mã máy:\n")
                append(program.words.mapIndexed { address, word -> "$address  0x${word.toString(16).uppercase().padStart(4, '0')}" }.joinToString("\n"))
              },
              true,
            )
          } catch (error: SdMERuntimeException) {
            MachineRunReport(error.message ?: "SdM-E dừng do lỗi khi chạy.", false, "E602")
          }
        }
      } else {
        val assembly = SdMAssembler.assemble(source)
        val program = assembly.program
        if (program == null) {
          MachineRunReport(assembly.error ?: "Không hợp dịch được chương trình SdM.", false)
        } else {
          try {
            val result = SdMVirtualMachine.run(program)
            MachineRunReport(
              buildString {
                if (requestedDebugStep) appendLine("Chế độ chạy từng bước chưa áp dụng cho SdM.")
                appendLine("Kết quả pt: ${result.output.joinToString(", ").ifEmpty { "(không có)" }}")
                appendLine("Lệnh: ${result.steps} • PC: ${result.pc}")
                appendLine("Thanh ghi: ${result.registers.mapIndexed { i, value -> "r$i=$value" }.joinToString("  ")}")
                if (program.symbols.isNotEmpty()) {
                  appendLine("Nhãn: ${program.symbols.entries.sortedBy { it.value }.joinToString(", ") { "${it.key}=${it.value}" }}")
                }
                appendLine()
                append("Mã máy:\n")
                append(program.words.mapIndexed { address, word -> "$address  0x${word.toString(16).uppercase().padStart(8, '0')}" }.joinToString("\n"))
              },
              true,
            )
          } catch (error: SdMRuntimeException) {
            MachineRunReport(error.message ?: "Máy SdM dừng do lỗi khi chạy.", false, "E602")
          }
        }
      }

      val diagnostics = if (report.success) {
        emptyList()
      } else {
        val assemblyMatch = Regex("""^Dòng (\d+): (.*)$""").matchEntire(report.output)
        val runtimeMatch = Regex("""\(dòng (\d+), ô \d+\)""").find(report.output)
        listOf(
          SdDiagnostic(
            code = report.errorCode,
            phase = if (report.errorCode == "E602") 4 else 2,
            line = assemblyMatch?.groupValues?.get(1)?.toIntOrNull()
              ?: runtimeMatch?.groupValues?.get(1)?.toIntOrNull()
              ?: 1,
            col = 1,
            fileName = entryFile,
            message = assemblyMatch?.groupValues?.get(2) ?: report.output,
          )
        )
      }
      _uiState.update {
        it.copy(
          isRunning = false,
          isPausedInDebug = false,
          diagnostics = diagnostics,
          consoleOutput = report.output,
          lastExitCode = if (report.success) 0 else -1,
          lastRunSucceeded = report.success,
          activeTab = WorkbenchTab.CONSOLE,
        )
      }
    }
  }

  private data class MachineRunReport(
    val output: String,
    val success: Boolean,
    val errorCode: String = "E601",
  )

  fun submitInteractiveStdin(inputLine: String) {
    val queue = activeInteractiveStdinQueue ?: return
    if (!_uiState.value.isRunning) return
    queue.offer(inputLine)
    _uiState.update {
      if (it.isRunning) it.copy(consoleOutput = it.consoleOutput + "> $inputLine\n") else it
    }
  }

  fun debugStepInto() {
    _uiState.update { it.copy(isPausedInDebug = false) }
    activeDebugController?.sendCommand(DebugCommand.STEP_INTO)
  }

  fun debugStepOver() {
    _uiState.update { it.copy(isPausedInDebug = false) }
    activeDebugController?.sendCommand(DebugCommand.STEP_OVER)
  }

  fun debugContinue() {
    _uiState.update { it.copy(isPausedInDebug = false) }
    activeDebugController?.sendCommand(DebugCommand.CONTINUE)
  }

  fun stopExecution() {
    activeDebugController?.sendCommand(DebugCommand.STOP)
    runJob?.cancel()
    activeInteractiveStdinQueue?.clear()
    activeInteractiveStdinQueue = null
    _uiState.update {
      it.copy(
        isRunning = false,
        isPausedInDebug = false,
        debugLine = null,
        waitingForStdinPrompt = null,
      )
    }
  }

  fun clearConsole() {
    _uiState.update { it.copy(consoleOutput = "") }
  }
}
