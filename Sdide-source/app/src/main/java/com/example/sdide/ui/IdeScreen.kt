package com.example.sdide.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SdOrangeLight
import com.example.ui.theme.SdppLimeBright
import com.example.ui.theme.WarnAmber
import com.example.sdide.projectmini.ProjectMiniNative
import com.example.sdide.engine.SdBackendGenerator
import com.example.sdide.engine.SdMachineTarget
import com.example.sdide.engine.SdTarget
import java.io.File

private fun copyAssetProjectMini(context: android.content.Context, assetName: String, destination: File) {
  destination.mkdirs()
  context.assets.list(assetName)?.forEach { child ->
    val inAsset = "$assetName/$child"
    val destinationChild = File(destination, child)
    val children = context.assets.list(inAsset)
    if (!children.isNullOrEmpty()) {
      copyAssetProjectMini(context, inAsset, destinationChild)
    } else {
      destinationChild.parentFile?.mkdirs()
      context.assets.open(inAsset).use { input ->
        destinationChild.outputStream().use { output -> input.copyTo(output) }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeScreen(
  state: IdeUiState,
  vm: SdIdeViewModel,
) {
  var showNewFileDialog by remember { mutableStateOf(false) }
  var showMoreMenu by remember { mutableStateOf(false) }
  var isWorkbenchExpanded by remember { mutableStateOf(true) }
  var showProjectMini by remember { mutableStateOf(false) }
  var projectMiniOutput by remember { mutableStateOf("") }
  var showBackendDialog by remember { mutableStateOf(false) }
  var backendTarget by remember { mutableStateOf(SdTarget.C99) }
  var backendOutput by remember { mutableStateOf("") }
  var showNativeIrDialog by remember { mutableStateOf(false) }
  var showMachineCodeDialog by remember { mutableStateOf(false) }
  var showSdmStudio by remember { mutableStateOf(false) }
  var showFindReplaceDialog by remember { mutableStateOf(false) }
  var showGoToLineDialog by remember { mutableStateOf(false) }
  var showImportProjectConfirm by remember { mutableStateOf(false) }
  var findQuery by remember { mutableStateOf("") }
  var replaceText by remember { mutableStateOf("") }
  var isSearchCaseSensitive by remember { mutableStateOf(false) }
  var findStatus by remember { mutableStateOf("") }
  var requestedLine by remember { mutableStateOf("") }
  var goToLineError by remember { mutableStateOf("") }
  var machineTarget by remember {
    mutableStateOf(SdMachineTarget.forAndroidAbi(android.os.Build.SUPPORTED_ABIS.firstOrNull()))
  }
  val context = LocalContext.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
  val keepWorkbenchVisibleForStdin = state.isRunning &&
    (state.waitingForStdinPrompt != null || state.activeTab == WorkbenchTab.CONSOLE)
  LaunchedEffect(state.waitingForStdinPrompt) {
    if (state.waitingForStdinPrompt != null) isWorkbenchExpanded = true
  }
  val exportProjectLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/zip"),
  ) { uri ->
    if (uri != null) vm.exportProject(uri)
  }
  val importProjectLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) vm.importProject(uri)
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface,
        ),
        title = {
          Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Sd IDE",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              val extBadge = when {
                state.activeFile.endsWith(".sdme", ignoreCase = true) -> ".sdme"
                state.activeFile.endsWith(".sdm", ignoreCase = true) -> ".sdm"
                state.activeFile.endsWith(".sdall") -> ".sdall"
                state.activeFile.endsWith(".sdpp") -> "Sd++"
                else -> "Sd 2"
              }
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
              ) {
                Text(
                  text = extBadge,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
            Text(
              text = state.projectName,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        actions = {
          // Debug / Step button
          FilledTonalIconButton(
            onClick = { vm.runProgram(startInDebugStep = true) },
            modifier = Modifier.testTag("debug_run_button"),
          ) {
            Icon(Icons.Default.BugReport, contentDescription = "Chạy từng bước gỡ lỗi", tint = WarnAmber)
          }

          Spacer(Modifier.width(4.dp))

          // Run or Stop button
          if (state.isRunning) {
            Button(
              onClick = { vm.stopExecution() },
              colors = ButtonDefaults.buttonColors(containerColor = ErrorRose),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.height(38.dp).testTag("stop_run_button"),
            ) {
              Icon(Icons.Default.Stop, contentDescription = "Dừng", modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Dừng", style = MaterialTheme.typography.labelMedium)
            }
          } else {
            Button(
              onClick = {
                isWorkbenchExpanded = true
                vm.runProgram(startInDebugStep = false)
              },
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
              modifier = Modifier.height(38.dp).testTag("run_program_button"),
            ) {
              Icon(Icons.Default.PlayArrow, contentDescription = "Chạy chương trình", modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Chạy", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
          }

          Box {
            IconButton(
              onClick = { showMoreMenu = true },
              modifier = Modifier.testTag("more_options_button"),
            ) {
              Icon(Icons.Default.MoreVert, contentDescription = "Tùy chọn thêm")
            }
            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
              DropdownMenuItem(
                text = { Text("Nhập dự án Sd IDE (.zip)") },
                leadingIcon = { Icon(Icons.Default.Code, contentDescription = null) },
                modifier = Modifier.testTag("import_project_button"),
                onClick = {
                  showImportProjectConfirm = true
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Xuất dự án Sd IDE (.zip)") },
                leadingIcon = { Icon(Icons.Default.Code, contentDescription = null) },
                modifier = Modifier.testTag("export_project_button"),
                onClick = {
                  exportProjectLauncher.launch("SdIDE-project.zip")
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Tìm / thay thế trong tệp") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.testTag("open_find_replace_button"),
                onClick = {
                  findStatus = ""
                  showFindReplaceDialog = true
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Đi tới dòng...") },
                leadingIcon = { Icon(Icons.Default.FormatListNumbered, contentDescription = null) },
                modifier = Modifier.testTag("open_go_to_line_button"),
                onClick = {
                  requestedLine = ""
                  goToLineError = ""
                  showGoToLineDialog = true
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = {
                  Text(if (state.preferences.darkTheme) "Giao diện Sáng (Giấy)" else "Giao diện Tối (Terminal)")
                },
                leadingIcon = {
                  Icon(
                    if (state.preferences.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = null,
                  )
                },
                onClick = {
                  vm.toggleTheme()
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Tăng cỡ chữ (${state.preferences.fontSizeSp + 1}sp)") },
                leadingIcon = { Icon(Icons.Default.FormatSize, contentDescription = null) },
                onClick = { vm.adjustFontSize(1) },
              )
              DropdownMenuItem(
                text = { Text("Giảm cỡ chữ (${state.preferences.fontSizeSp - 1}sp)") },
                leadingIcon = { Icon(Icons.Default.FormatSize, contentDescription = null) },
                onClick = { vm.adjustFontSize(-1) },
              )
              DropdownMenuItem(
                text = { Text("Đặt '${state.activeFile}' làm tệp chạy chính (★)") },
                leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, tint = SdOrangeLight) },
                onClick = {
                  vm.setEntryFile(state.activeFile)
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Biên dịch / xem Native IR") },
                leadingIcon = { Icon(Icons.Default.Memory, contentDescription = null) },
                modifier = Modifier.testTag("open_native_ir_button"),
                onClick = {
                  vm.compileNativeModule()
                  showNativeIrDialog = true
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Máy SdM v11: hợp dịch & mô phỏng") },
                leadingIcon = { Icon(Icons.Default.Memory, contentDescription = null) },
                modifier = Modifier.testTag("open_sdm_studio_button"),
                onClick = {
                  showSdmStudio = true
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Sinh mã máy CPU") },
                leadingIcon = { Icon(Icons.Default.Memory, contentDescription = null) },
                modifier = Modifier.testTag("open_machine_code_button"),
                onClick = {
                  vm.compileMachineCode(machineTarget)
                  showMachineCodeDialog = true
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Chạy Project Mini") },
                leadingIcon = { Icon(Icons.Default.SubdirectoryArrowRight, contentDescription = null) },
                modifier = Modifier.testTag("open_project_mini_button"),
                onClick = {
                  val target = context.filesDir.resolve("Project_Mini")
                  if (!target.exists()) copyAssetProjectMini(context, "Project_Mini", target)
                  projectMiniOutput = ProjectMiniNative.runProject(target.absolutePath)
                  showProjectMini = true
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Giáo trình và thư viện") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
                modifier = Modifier.testTag("open_curriculum_button"),
                onClick = {
                  vm.setCurriculumSheetVisible(true)
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Xuất mã C (sdc -S)") },
                leadingIcon = { Icon(Icons.Default.Code, contentDescription = null) },
                modifier = Modifier.testTag("open_c_transpiler_button"),
                onClick = {
                  vm.setCViewerVisible(true)
                  showMoreMenu = false
                },
              )
              DropdownMenuItem(
                text = { Text("Xuất mã C99") },
                leadingIcon = { Icon(Icons.Default.Code, contentDescription = null) },
                onClick = {
                  showBackendDialog = true
                  showMoreMenu = false
                },
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .consumeWindowInsets(innerPadding)
        .imePadding(),
    ) {
      // File Explorer Tabs Row
      FileTabsStrip(
        files = state.files.keys.toList(),
        activeFile = state.activeFile,
        entryFile = state.entryFile,
        onSelectFile = { vm.switchFile(it) },
        onSetEntryFile = { vm.setEntryFile(it) },
        onDeleteFile = { vm.deleteFile(it) },
        onAddFile = { showNewFileDialog = true },
      )

      // Adaptive Editor + Workbench Layout
      BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
        val isWideTablet = maxWidth >= 720.dp

        if (isWideTablet) {
          Row(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.weight(0.56f).fillMaxHeight()) {
              SdCodeEditor(
                value = state.editorValue,
                onValueChange = vm::onEditorValueChange,
                fontSizeSp = state.preferences.fontSizeSp,
                showLineNumbers = state.preferences.showLineNumbers,
                diagnostics = state.diagnostics.filter { it.fileName == null || it.fileName == state.activeFile },
                breakpoints = state.breakpoints,
                debugLine = state.debugLine,
                scrollToLineRequest = state.scrollToLineRequest,
                onToggleBreakpoint = vm::toggleBreakpoint,
                modifier = Modifier.weight(1f),
              )
              QuickSymbolAccessoryBar(
                value = state.editorValue,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                onUndo = vm::undo,
                onRedo = vm::redo,
                onInsertSnippet = vm::insertSnippet,
                onApplyCompletion = vm::onEditorValueChange,
              )
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outline)
            WorkbenchPanel(
              state = state,
              onSelectTab = vm::selectTab,
              onJumpToProblem = vm::jumpToProblem,
              onClearConsole = vm::clearConsole,
              onUpdateStdin = vm::updateStdinText,
              onSubmitInteractiveStdin = vm::submitInteractiveStdin,
              onStepInto = vm::debugStepInto,
              onStepOver = vm::debugStepOver,
              onContinue = vm::debugContinue,
              onStop = vm::stopExecution,
              onInsertRegister = vm::insertCustomRegisterAtCursor,
              modifier = Modifier.weight(0.44f).fillMaxHeight(),
            )
          }
        } else {
          Column(modifier = Modifier.fillMaxSize()) {
            Box(
              modifier = Modifier
                .weight(
                  when {
                    isImeVisible && keepWorkbenchVisibleForStdin -> 0.3f
                    isWorkbenchExpanded -> 0.56f
                    else -> 1f
                  },
                )
                .fillMaxWidth(),
            ) {
              SdCodeEditor(
                value = state.editorValue,
                onValueChange = vm::onEditorValueChange,
                fontSizeSp = state.preferences.fontSizeSp,
                showLineNumbers = state.preferences.showLineNumbers,
                diagnostics = state.diagnostics.filter { it.fileName == null || it.fileName == state.activeFile },
                breakpoints = state.breakpoints,
                debugLine = state.debugLine,
                scrollToLineRequest = state.scrollToLineRequest,
                onToggleBreakpoint = vm::toggleBreakpoint,
                modifier = Modifier.fillMaxSize(),
              )
            }

            // Toggle bar for compact workbench collapse/expand
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clickable {
                  if (isImeVisible) {
                    keyboardController?.hide()
                    isWorkbenchExpanded = true
                  } else {
                    isWorkbenchExpanded = !isWorkbenchExpanded
                  }
                }
                .testTag("toggle_workbench_bar"),
            ) {
              Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = when {
                    isImeVisible && keepWorkbenchVisibleForStdin -> "Đang nhập dữ liệu cho chương trình • chạm để ẩn bàn phím"
                    isImeVisible -> "Đang nhập mã • chạm để ẩn bàn phím và mở bảng công cụ"
                    isWorkbenchExpanded -> "Thu gọn bảng kết quả"
                    else -> "Mở bảng kết quả / Gỡ lỗi"
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                  imageVector = if (isWorkbenchExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                  contentDescription = "Thu gọn hoặc mở rộng bảng dưới",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
            }

            AnimatedVisibility(
              visible = isWorkbenchExpanded && (!isImeVisible || keepWorkbenchVisibleForStdin),
              modifier = Modifier
                .weight(if (isImeVisible && keepWorkbenchVisibleForStdin) 0.7f else 0.44f)
                .fillMaxWidth(),
            ) {
              WorkbenchPanel(
                state = state,
                onSelectTab = vm::selectTab,
                onJumpToProblem = vm::jumpToProblem,
                onClearConsole = vm::clearConsole,
                onUpdateStdin = vm::updateStdinText,
                onSubmitInteractiveStdin = vm::submitInteractiveStdin,
                onStepInto = vm::debugStepInto,
                onStepOver = vm::debugStepOver,
                onContinue = vm::debugContinue,
                onStop = vm::stopExecution,
                onInsertRegister = vm::insertCustomRegisterAtCursor,
              )
            }

            QuickSymbolAccessoryBar(
              value = state.editorValue,
              canUndo = state.canUndo,
              canRedo = state.canRedo,
              onUndo = vm::undo,
              onRedo = vm::redo,
              onInsertSnippet = vm::insertSnippet,
              onApplyCompletion = vm::onEditorValueChange,
            )
          }
        }
      }
    }
  }

  if (showNewFileDialog) {
    NewFileDialog(
      onDismiss = { showNewFileDialog = false },
      onCreate = { name ->
        vm.createNewFile(name)
        showNewFileDialog = false
      },
    )
  }

  if (state.showCurriculumSheet) {
    CurriculumAndReferenceSheet(
      onDismiss = { vm.setCurriculumSheetVisible(false) },
      onSelectSample = { sample -> vm.loadSampleProject(sample) },
    )
  }

  if (state.showCViewer) {
    CTranspilerDialog(
      cCode = state.cSourceCode,
      exportIssue = state.cExportIssue,
      foreignSources = state.foreignSources,
      onDismiss = { vm.setCViewerVisible(false) },
    )
  }

  if (showProjectMini) {
    AlertDialog(
      onDismissRequest = { showProjectMini = false },
      title = { Text("Project Mini") },
      text = {
        SelectionContainer {
          Text(
            projectMiniOutput,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 12.sp,
            modifier = Modifier
              .fillMaxWidth()
              .height(360.dp)
              .verticalScroll(rememberScrollState())
          )
        }
      },
      confirmButton = {
        TextButton(onClick = { showProjectMini = false }) { Text("Dong") }
      },
    )
  }

  if (showBackendDialog) {
    AlertDialog(
      onDismissRequest = { showBackendDialog = false },
      title = { Text("Chọn backend xuất mã") },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SdTarget.entries.forEach { target ->
            Button(
              onClick = {
                backendTarget = target
                backendOutput = SdBackendGenerator.generate(target, state.cSourceCode).source
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(if (backendTarget == target && backendOutput.isNotBlank()) "✓ ${target.label}" else target.label)
            }
          }
          if (backendOutput.isNotBlank()) {
            HorizontalDivider()
            Text("Mã nguồn ${backendTarget.label}", style = MaterialTheme.typography.titleSmall)
            SelectionContainer {
              Text(
                backendOutput,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(max = 260.dp)
                  .verticalScroll(rememberScrollState()),
              )
            }
          } else if (state.cExportIssue != null) {
            Text(
              state.cExportIssue,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showBackendDialog = false }) { Text("Đóng") }
      },
    )
  }

  if (showNativeIrDialog) {
    AlertDialog(
      onDismissRequest = { showNativeIrDialog = false },
      title = { Text("Native IR Sd/Sd++") },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Compiler AST trực tiếp - không phụ thuộc C99", style = MaterialTheme.typography.labelMedium)
          SelectionContainer {
            Text(
              text = if (!state.nativeIrCode.isNullOrBlank()) {
                state.nativeIrCode + "\n\n; Wordcode:\n" + (state.nativeWordCode ?: "")
              } else {
                "// Sửa lỗi/Cú pháp trước khi phát sinh Native IR."
              },
              fontFamily = JetBrainsMonoFamily,
              fontSize = 11.sp,
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            )
          }

        }
      },
      confirmButton = {
        TextButton(onClick = { showNativeIrDialog = false }) { Text("Đóng") }
      },
    )
  }

  if (showMachineCodeDialog) {
    AlertDialog(
      onDismissRequest = { showMachineCodeDialog = false },
      title = { Text("Mã máy CPU") },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            "Chọn ABI đích. Nút Chạy vẫn thực thi đầy đủ chương trình bằng interpreter trong ứng dụng.",
            style = MaterialTheme.typography.bodySmall,
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SdMachineTarget.entries) { target ->
              Button(
                onClick = {
                  machineTarget = target
                  vm.compileMachineCode(target)
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("machine_target_${target.abi}"),
              ) {
                Text(if (machineTarget == target) "✓ ${target.label}" else target.label)
              }
            }
          }
          HorizontalDivider()
          SelectionContainer {
            Text(
              text = state.machineCodeOutput ?: state.machineCodeError
                ?: "Chưa có mã máy để hiển thị.",
              fontFamily = JetBrainsMonoFamily,
              fontSize = 11.sp,
              color = if (state.machineCodeOutput == null) ErrorRose else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showMachineCodeDialog = false }) { Text("Đóng") }
      },
    )
  }

  if (showSdmStudio) {
    SdMStudioDialog(onDismiss = { showSdmStudio = false })
  }

  if (showFindReplaceDialog) {
    AlertDialog(
      onDismissRequest = { showFindReplaceDialog = false },
      title = { Text("Tìm và thay thế — ${state.activeFile}") },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = findQuery,
            onValueChange = { findQuery = it },
            label = { Text("Tìm") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("find_query_input"),
          )
          OutlinedTextField(
            value = replaceText,
            onValueChange = { replaceText = it },
            label = { Text("Thay bằng") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("replace_text_input"),
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = isSearchCaseSensitive,
              onCheckedChange = { isSearchCaseSensitive = it },
            )
            Text("Phân biệt chữ hoa/thường")
          }
          if (findStatus.isNotBlank()) {
            Text(findStatus, style = MaterialTheme.typography.bodySmall)
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                findStatus = if (vm.findNext(findQuery, isSearchCaseSensitive)) {
                  "Đã tìm thấy kết quả tiếp theo."
                } else {
                  "Không tìm thấy “$findQuery”."
                }
              },
              enabled = findQuery.isNotEmpty(),
              modifier = Modifier.weight(1f).testTag("find_next_button"),
            ) {
              Text("Tìm tiếp")
            }
            Button(
              onClick = {
                val result = vm.replaceCurrentOrFind(findQuery, replaceText, isSearchCaseSensitive)
                findStatus = when {
                  result.replaced && result.nextMatchFound -> "Đã thay; đã chọn kết quả tiếp theo."
                  result.replaced -> "Đã thay kết quả hiện tại."
                  result.nextMatchFound -> "Chưa thay; đã chọn kết quả tiếp theo."
                  else -> "Không tìm thấy “$findQuery”."
                }
              },
              enabled = findQuery.isNotEmpty(),
              modifier = Modifier.weight(1f).testTag("replace_current_button"),
            ) {
              Text("Thay")
            }
          }
          Button(
            onClick = {
              val count = vm.replaceAll(findQuery, replaceText, isSearchCaseSensitive)
              findStatus = if (count == 0) "Không tìm thấy “$findQuery”." else "Đã thay $count vị trí trong tệp này."
            },
            enabled = findQuery.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().testTag("replace_all_button"),
          ) {
            Text("Thay tất cả trong tệp")
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showFindReplaceDialog = false }) { Text("Đóng") }
      },
    )
  }

  if (showGoToLineDialog) {
    AlertDialog(
      onDismissRequest = { showGoToLineDialog = false },
      title = { Text("Đi tới dòng — ${state.activeFile}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = requestedLine,
            onValueChange = { requestedLine = it.filter { char -> char.isDigit() } },
            label = { Text("Số dòng") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("go_to_line_input"),
          )
          if (goToLineError.isNotBlank()) {
            Text(goToLineError, color = ErrorRose, style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val line = requestedLine.toIntOrNull()
            if (line != null && vm.jumpToLine(line)) {
              showGoToLineDialog = false
            } else {
              goToLineError = "Nhập số dòng từ 1 đến ${state.editorValue.text.count { it == '\n' } + 1}."
            }
          },
          enabled = requestedLine.isNotEmpty(),
          modifier = Modifier.testTag("confirm_go_to_line_button"),
        ) {
          Text("Đi tới")
        }
      },
      dismissButton = {
        TextButton(onClick = { showGoToLineDialog = false }) { Text("Hủy") }
      },
    )
  }

  if (showImportProjectConfirm) {
    AlertDialog(
      onDismissRequest = { showImportProjectConfirm = false },
      title = { Text("Nhập dự án ZIP?") },
      text = {
        Text(
          "Dự án hiện tại sẽ được thay thế sau khi tệp ZIP được kiểm tra hợp lệ. " +
            "Hãy xuất bản sao lưu nếu muốn giữ lại các tệp hiện tại.",
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showImportProjectConfirm = false
            importProjectLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed"))
          },
          modifier = Modifier.testTag("confirm_import_project_button"),
        ) {
          Text("Chọn ZIP")
        }
      },
      dismissButton = {
        TextButton(onClick = { showImportProjectConfirm = false }) { Text("Hủy") }
      },
    )
  }

  if (state.workspaceOperationBusy) {
    AlertDialog(
      onDismissRequest = {},
      title = { Text("Đang xử lý dự án") },
      text = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
          Text("Đang đọc/ghi tệp dự án…")
        }
      },
      confirmButton = {},
    )
  }

  state.workspaceStatusMessage?.let { message ->
    AlertDialog(
      onDismissRequest = vm::dismissWorkspaceStatus,
      title = { Text("Dự án") },
      text = { Text(message) },
      confirmButton = {
        TextButton(onClick = vm::dismissWorkspaceStatus) { Text("Đóng") }
      },
    )
  }
}

@Composable
private fun FileTabsStrip(
  files: List<String>,
  activeFile: String,
  entryFile: String,
  onSelectFile: (String) -> Unit,
  onSetEntryFile: (String) -> Unit,
  onDeleteFile: (String) -> Unit,
  onAddFile: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column {
      LazyRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        items(files) { file ->
          val isActive = file == activeFile
          val isEntry = file == entryFile
          val bg = if (isActive) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant
          val border = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)

          Row(
            modifier = Modifier
              .height(36.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(bg)
              .border(1.dp, border, RoundedCornerShape(8.dp))
              .clickable { onSelectFile(file) }
              .padding(start = 8.dp, end = 4.dp)
              .testTag("file_tab_$file"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (isEntry) Icons.Default.Star else Icons.Default.StarOutline,
              contentDescription = if (isEntry) "Tệp chạy chính" else "Đặt làm tệp chạy chính",
              tint = if (isEntry) SdOrangeLight else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier
                .size(16.dp)
                .clickable { onSetEntryFile(file) },
            )
            Text(
              text = file,
              fontFamily = JetBrainsMonoFamily,
              fontSize = 12.sp,
              fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
              color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (files.size > 1) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Xóa tệp $file",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                  .size(16.dp)
                  .clickable { onDeleteFile(file) },
              )
            }
          }
        }
        item {
          IconButton(
            onClick = onAddFile,
            modifier = Modifier.size(36.dp).testTag("add_file_button"),
          ) {
            Icon(Icons.Default.Add, contentDescription = "Tạo tệp mới", tint = SdppLimeBright)
          }
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
  }
}

@Composable
private fun NewFileDialog(
  onDismiss: () -> Unit,
  onCreate: (String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Tạo tệp mã nguồn mới") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Tệp Sd: .sd, .sdpp, .sdall; máy ảo: .sdm (SdM 32-bit), .sdme (SdM-E 16-bit).",
          style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Ví dụ: tien_ich.sd, main.sdm hoặc main.sdme") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_file_name_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(name) },
        enabled = name.isNotBlank(),
        modifier = Modifier.testTag("confirm_new_file_button"),
      ) {
        Text("Tạo")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Hủy")
      }
    },
  )
}
