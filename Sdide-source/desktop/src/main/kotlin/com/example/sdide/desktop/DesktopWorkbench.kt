package com.example.sdide.desktop

import com.example.sdide.data.CurriculumExamples
import com.example.sdide.engine.DebugCommand
import com.example.sdide.engine.DebugController
import com.example.sdide.engine.DebugSnapshot
import com.example.sdide.engine.SdDiagnostic
import com.example.sdide.engine.SdIdeEngine
import com.example.sdide.engine.SdMEAssembler
import com.example.sdide.engine.SdMEVirtualMachine
import com.example.sdide.engine.SdMAssembler
import com.example.sdide.engine.SdMVirtualMachine
import com.example.sdide.engine.StdinProvider
import com.example.sdide.engine.WorkspaceFileBridge
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.Font
import java.awt.GridLayout
import java.awt.event.InputEvent
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.nio.file.Files
import java.nio.file.Path
import java.util.LinkedHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.prefs.Preferences
import javax.swing.AbstractAction
import javax.swing.BorderFactory
import javax.swing.DefaultListModel
import javax.swing.JFileChooser
import javax.swing.JFrame
import javax.swing.JList
import javax.swing.JMenu
import javax.swing.JMenuBar
import javax.swing.JMenuItem
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JSplitPane
import javax.swing.JTabbedPane
import javax.swing.JTextArea
import javax.swing.JTextField
import javax.swing.JTextPane
import javax.swing.KeyStroke
import javax.swing.ListSelectionModel
import javax.swing.SwingUtilities
import javax.swing.Timer
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.text.SimpleAttributeSet
import javax.swing.text.StyleConstants
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import javax.swing.JTree
import kotlin.concurrent.thread

private data class EditorTab(
  val key: String,
  val editor: JTextPane,
  val lineNumbers: JTextArea,
  var savedText: String,
)

private data class DesktopCommand(
  val id: String,
  val title: String,
  val defaultKey: KeyStroke?,
  val action: () -> Unit,
) {
  var key: KeyStroke? = defaultKey
}

private data class FileTreeEntry(
  val key: String,
  val label: String,
  val isFile: Boolean,
) {
  override fun toString(): String = label
}

class DesktopWorkbench {
  private val frame = JFrame("Sd IDE")
  private val preferences = Preferences.userNodeForPackage(DesktopWorkbench::class.java)
  private val editors = LinkedHashMap<String, EditorTab>()
  private val breakpoints = LinkedHashMap<String, MutableSet<Int>>()
  private val commands = LinkedHashMap<String, DesktopCommand>()
  private val registeredStrokes = mutableSetOf<KeyStroke>()
  private val fileTree = JTree(DefaultMutableTreeNode("Dự án"))
  private val editorTabs = JTabbedPane()
  private val output = JTextArea()
  private val problems = JTextArea()
  private val debuggerView = JTextArea()
  private val terminalOutput = JTextArea()
  private val terminalInput = JTextField()
  private val stdinOutput = JTextArea()
  private val stdinInput = JTextField()
  private val bottomTabs = JTabbedPane()
  private val status = javax.swing.JLabel("Sẵn sàng")
  private val inputQueue = LinkedBlockingQueue<String>()
  private val stopRequested = java.util.concurrent.atomic.AtomicBoolean(false)
  private var workspace: DesktopWorkspace? = null
  private var activeDebugController: DebugController? = null
  @Volatile private var activeProcess: Process? = null
  private var running = false
  private var generatedExecutable: Path? = null

  init {
    frame.defaultCloseOperation = JFrame.DO_NOTHING_ON_CLOSE
    frame.minimumSize = Dimension(1000, 680)
    frame.size = Dimension(1440, 920)
    frame.setLocationRelativeTo(null)
    frame.contentPane.layout = BorderLayout()

    configureTextAreas()
    registerCommands()
    buildMenus()
    configureFileTree()
    configureBottomTabs()
    val vertical = JSplitPane(JSplitPane.VERTICAL_SPLIT, buildEditorArea(), buildBottomArea())
    vertical.resizeWeight = 0.73
    val horizontal = JSplitPane(JSplitPane.HORIZONTAL_SPLIT, JScrollPane(fileTree), vertical)
    horizontal.resizeWeight = 0.20
    frame.add(buildToolbar(), BorderLayout.NORTH)
    frame.add(horizontal, BorderLayout.CENTER)
    frame.add(status, BorderLayout.SOUTH)
    installShortcuts()

    frame.addWindowListener(object : java.awt.event.WindowAdapter() {
      override fun windowClosing(event: java.awt.event.WindowEvent) {
        if (confirmDiscardOrSave()) {
          stopExecution()
          frame.dispose()
        }
      }
    })
  }

  fun show() {
    frame.isVisible = true
  }

  fun openStartupWorkspace() {
    val starter = Path.of(
      System.getProperty("user.home"),
      "Documents",
      "Sd IDE",
      "Getting Started",
    )
    runCatching {
      if (!Files.exists(starter)) {
        DesktopWorkspace.create(starter)
      } else {
        val loaded = DesktopWorkspace.open(starter)
        if (loaded.files.isNotEmpty()) loaded
        else {
          val containsOtherFiles = Files.list(starter).use {
            it.anyMatch { child -> child.fileName.toString() != ".sdide_entry" }
          }
          require(!containsOtherFiles) { "Thư mục khởi động có tệp không phải mã nguồn; hãy chọn một thư mục dự án khác." }
          DesktopWorkspace.create(starter)
        }
      }
    }.onSuccess(::setWorkspace).onFailure(::showError)
  }

  fun openPath(path: Path) {
    if (!canSwitchWorkspace()) return
    runCatching {
      if (Files.isDirectory(path)) DesktopWorkspace.open(path) else DesktopWorkspace.openFile(path)
    }.onSuccess(::setWorkspace).onFailure(::showError)
  }

  private fun configureTextAreas() {
    listOf(output, problems, debuggerView, terminalOutput, stdinOutput).forEach {
      it.isEditable = false
      it.font = Font(Font.MONOSPACED, Font.PLAIN, 13)
      it.background = Color(0x18, 0x1B, 0x22)
      it.foreground = Color(0xD6, 0xDE, 0xEB)
      it.caretColor = it.foreground
      it.border = BorderFactory.createEmptyBorder(8, 8, 8, 8)
    }
    problems.foreground = Color(0xFF, 0xCA, 0x78)
  }

  private fun buildMenus() {
    val bar = JMenuBar()
    val file = JMenu("Tệp")
    file.add(item("newProject", "Dự án mới"))
    file.add(item("openProject", "Mở thư mục dự án..."))
    file.add(item("openFile", "Mở tệp..."))
    file.add(item("newFile", "Tệp mới..."))
    file.add(item("save", "Lưu tệp"))
    file.add(item("saveAll", "Lưu tất cả"))
    file.add(item("setEntry", "Đặt tệp hiện tại làm entry"))
    file.addSeparator()
    file.add(item("commandPalette", "Bảng lệnh..."))
    file.add(item("customizeShortcuts", "Tùy chỉnh phím tắt..."))

    val edit = JMenu("Chỉnh sửa")
    edit.add(item("find", "Tìm trong tệp..."))
    edit.add(item("toggleBreakpoint", "Bật/tắt breakpoint"))

    val run = JMenu("Chạy")
    run.add(item("check", "Kiểm tra cú pháp"))
    run.add(item("run", "Chạy entry"))
    run.add(item("debug", "Gỡ lỗi entry"))
    run.add(item("step", "Bước tiếp"))
    run.add(item("continue", "Tiếp tục"))
    run.add(item("stop", "Dừng"))
    run.add(item("buildC", "Biên dịch C99 thành chương trình native..."))
    run.add(item("runNative", "Chạy chương trình native đã biên dịch"))

    val git = JMenu("Git")
    git.add(item("gitStatus", "Status"))
    git.add(item("gitDiff", "Diff"))
    git.add(item("gitHistory", "Lịch sử"))
    git.add(item("gitStage", "Stage tất cả thay đổi..."))
    git.add(item("gitCommit", "Commit staged changes..."))

    val view = JMenu("Xem")
    view.add(item("terminal", "Hiện terminal"))
    view.add(item("commandPalette", "Bảng lệnh..."))

    val examples = JMenu("Ví dụ giáo trình")
    CurriculumExamples.samples.forEach { sample ->
      examples.add(JMenuItem("${sample.chapter}: ${sample.title}").apply {
        addActionListener {
          runCatching { openCurriculumExample(sample.id) }.onFailure(::showError)
        }
      })
    }

    bar.add(file)
    bar.add(examples)
    bar.add(edit)
    bar.add(run)
    bar.add(git)
    bar.add(view)
    frame.jMenuBar = bar
  }

  private fun registerCommands() {
    fun ctrl(key: Int, shift: Boolean = false) =
      KeyStroke.getKeyStroke(key, InputEvent.CTRL_DOWN_MASK or if (shift) InputEvent.SHIFT_DOWN_MASK else 0)

    register("newProject", "Dự án mới", null, ::newProject)
    register("openProject", "Mở thư mục dự án", ctrl(KeyEvent.VK_O, shift = true), ::openProject)
    register("openFile", "Mở tệp", ctrl(KeyEvent.VK_O), ::openFile)
    register("newFile", "Tạo tệp", ctrl(KeyEvent.VK_N), ::newFile)
    register("save", "Lưu tệp", ctrl(KeyEvent.VK_S), ::saveActiveFile)
    register("saveAll", "Lưu tất cả", ctrl(KeyEvent.VK_S, shift = true), ::saveAll)
    register("setEntry", "Đặt entry", null, ::setEntryFile)
    register("commandPalette", "Mở bảng lệnh", ctrl(KeyEvent.VK_P, shift = true), ::showCommandPalette)
    register("customizeShortcuts", "Tùy chỉnh phím tắt", null, ::customizeShortcuts)
    register("find", "Tìm trong tệp", ctrl(KeyEvent.VK_F), ::findInFile)
    register("toggleBreakpoint", "Bật/tắt breakpoint", KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), ::toggleBreakpoint)
    register("check", "Kiểm tra cú pháp", KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0), ::checkProject)
    register("run", "Chạy entry", KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), ::runProject)
    register("debug", "Gỡ lỗi entry", KeyStroke.getKeyStroke(KeyEvent.VK_F5, InputEvent.SHIFT_DOWN_MASK), ::debugProject)
    register("step", "Bước tiếp", KeyStroke.getKeyStroke(KeyEvent.VK_F10, 0), ::debugStep)
    register("continue", "Tiếp tục", KeyStroke.getKeyStroke(KeyEvent.VK_F5, InputEvent.CTRL_DOWN_MASK), ::debugContinue)
    register("stop", "Dừng thực thi", KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), ::stopExecution)
    register("buildC", "Biên dịch thành chương trình native", null, ::buildCProgram)
    register("runNative", "Chạy chương trình native", null, ::runNativeProgram)
    register("gitStatus", "Git status", null) { runGit(listOf("status", "--short", "--branch"), "Git status") }
    register("gitDiff", "Git diff", null) { runGit(listOf("diff", "--no-color"), "Git diff") }
    register("gitHistory", "Git history", null) { runGit(listOf("log", "--oneline", "--decorate", "-20"), "Git history") }
    register("gitStage", "Stage tất cả thay đổi", null, ::gitStageAll)
    register("gitCommit", "Commit staged changes", null, ::gitCommit)
    register("terminal", "Hiện terminal", null) { bottomTabs.selectedIndex = 3; terminalInput.requestFocusInWindow() }
  }

  private fun register(id: String, title: String, key: KeyStroke?, action: () -> Unit) {
    val savedKey = preferences.get("shortcut.$id", null)
    commands[id] = DesktopCommand(id, title, key, action).also {
      it.key = if (savedKey == null) key else savedKey.takeIf(String::isNotBlank)?.let(KeyStroke::getKeyStroke)
    }
  }

  private fun item(id: String, title: String): JMenuItem =
    JMenuItem(title).apply {
      addActionListener {
        runCatching { commands[id]?.action?.invoke() ?: error("Không tìm thấy lệnh '$id'.") }
          .onFailure(::showError)
      }
    }

  private fun installShortcuts() {
    val inputMap = frame.rootPane.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW)
    val actionMap = frame.rootPane.actionMap
    registeredStrokes.forEach(inputMap::remove)
    registeredStrokes.clear()
    commands.values.forEach { command ->
      val stroke = command.key ?: return@forEach
      inputMap.put(stroke, command.id)
      actionMap.put(command.id, object : AbstractAction() {
        override fun actionPerformed(event: java.awt.event.ActionEvent?) {
          runCatching(command.action).onFailure(::showError)
        }
      })
      registeredStrokes += stroke
    }
  }

  private fun configureFileTree() {
    fileTree.isRootVisible = true
    fileTree.selectionModel.selectionMode = ListSelectionModel.SINGLE_SELECTION
    fileTree.addTreeSelectionListener {
      val selected = fileTree.lastSelectedPathComponent as? DefaultMutableTreeNode ?: return@addTreeSelectionListener
      val entry = selected.userObject as? FileTreeEntry ?: return@addTreeSelectionListener
      if (entry.isFile) openEditor(entry.key)
    }
    fileTree.addMouseListener(object : java.awt.event.MouseAdapter() {
      override fun mouseClicked(event: java.awt.event.MouseEvent) {
        if (event.clickCount == 2) {
          val path = fileTree.getPathForLocation(event.x, event.y) ?: return
          fileTree.selectionPath = path
          val node = path.lastPathComponent as? DefaultMutableTreeNode ?: return
          val entry = node.userObject as? FileTreeEntry ?: return
          if (entry.isFile) openEditor(entry.key)
        }
      }
    })
  }

  private fun configureBottomTabs() {
    bottomTabs.addTab("Đầu ra", JScrollPane(output))
    bottomTabs.addTab("Lỗi & cảnh báo", JScrollPane(problems))
    bottomTabs.addTab("Gỡ lỗi", JScrollPane(debuggerView))
    val terminalPanel = JPanel(BorderLayout(4, 4))
    terminalPanel.add(JScrollPane(terminalOutput), BorderLayout.CENTER)
    terminalPanel.add(terminalInput, BorderLayout.SOUTH)
    terminalInput.toolTipText = "Nhập lệnh terminal rồi nhấn Enter"
    terminalInput.addActionListener { executeTerminalCommand() }
    bottomTabs.addTab("Terminal", terminalPanel)
    val stdinPanel = JPanel(BorderLayout(4, 4))
    stdinPanel.add(JScrollPane(stdinOutput), BorderLayout.CENTER)
    stdinPanel.add(stdinInput, BorderLayout.SOUTH)
    stdinInput.toolTipText = "Nhập dữ liệu cho chương trình đang chờ stdin"
    stdinInput.addActionListener {
      inputQueue.offer(stdinInput.text)
      stdinOutput.append("${stdinInput.text}\n")
      stdinInput.text = ""
    }
    bottomTabs.addTab("stdin", stdinPanel)
  }

  private fun buildEditorArea(): JPanel {
    val panel = JPanel(BorderLayout())
    panel.add(editorTabs, BorderLayout.CENTER)
    return panel
  }

  private fun buildBottomArea(): JPanel {
    val panel = JPanel(BorderLayout())
    panel.add(bottomTabs, BorderLayout.CENTER)
    return panel
  }

  private fun buildToolbar(): JPanel {
    val toolbar = JPanel(java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 5, 5))
    listOf(
      "openProject" to "Mở dự án",
      "newFile" to "Tệp mới",
      "saveAll" to "Lưu",
      "check" to "Kiểm tra",
      "run" to "Chạy",
      "debug" to "Gỡ lỗi",
      "step" to "Bước",
      "continue" to "Tiếp tục",
      "stop" to "Dừng",
      "buildC" to "Build C99",
      "terminal" to "Terminal",
      "commandPalette" to "Lệnh",
    ).forEach { (id, label) ->
      toolbar.add(javax.swing.JButton(label).apply {
        addActionListener {
          runCatching { commands.getValue(id).action() }.onFailure(::showError)
        }
      })
    }
    return toolbar
  }

  private fun setWorkspace(next: DesktopWorkspace, confirmChanges: Boolean = true) {
    if (!canSwitchWorkspace()) return
    if (confirmChanges && workspace != null && !confirmDiscardOrSave()) return
    activeDebugController = null
    generatedExecutable = null
    workspace = next
    editors.clear()
    editorTabs.removeAll()
    refreshFileTree()
    next.mainFile?.let(::openEditor)
    frame.title = "Sd IDE — ${next.name}"
    status.text = "${next.root} | Entry: ${next.mainFile ?: "chưa chọn"}"
    appendOutput("Đã mở dự án ${next.name}\n")
  }

  private fun refreshFileTree() {
    val current = workspace ?: return
    val rootNode = DefaultMutableTreeNode(FileTreeEntry("", current.name, false))
    val directories = mutableMapOf("" to rootNode)
    current.files.keys.sorted().forEach { key ->
      val pieces = key.split('/')
      var parentKey = ""
      pieces.dropLast(1).forEach { part ->
        val childKey = if (parentKey.isEmpty()) part else "$parentKey/$part"
        val parent = directories.getValue(parentKey)
        val node = directories.getOrPut(childKey) {
          DefaultMutableTreeNode(FileTreeEntry(childKey, part, false)).also(parent::add)
        }
        parentKey = childKey
      }
      val fileNode = DefaultMutableTreeNode(FileTreeEntry(key, pieces.last(), true))
      directories.getValue(parentKey).add(fileNode)
    }
    fileTree.model = DefaultTreeModel(rootNode)
    for (row in 0 until fileTree.rowCount) fileTree.expandRow(row)
  }

  private fun openEditor(key: String) {
    val current = workspace ?: return
    val content = current.files[key] ?: return
    val tab = editors[key]
    if (tab != null) {
      editorTabs.selectedComponent = tab.editor.parent.parent
      return
    }
    val editor = JTextPane()
    editor.font = Font(Font.MONOSPACED, Font.PLAIN, 15)
    editor.background = Color(0x1E, 0x22, 0x2A)
    editor.foreground = Color(0xD6, 0xDE, 0xEB)
    editor.caretColor = editor.foreground
    editor.selectionColor = Color(0x34, 0x45, 0x5E)
    editor.text = content
    val lineNumbers = JTextArea()
    lineNumbers.isEditable = false
    lineNumbers.font = editor.font
    lineNumbers.background = Color(0x18, 0x1B, 0x22)
    lineNumbers.foreground = Color(0x82, 0x8B, 0x9A)
    lineNumbers.border = BorderFactory.createEmptyBorder(4, 8, 4, 8)
    val scroll = JScrollPane(editor)
    scroll.setRowHeaderView(lineNumbers)
    val entry = EditorTab(key, editor, lineNumbers, content)
    editors[key] = entry
    editorTabs.addTab(tabLabel(entry), scroll)
    editorTabs.selectedComponent = scroll
    refreshLineNumbers(entry)
    val highlightTimer = Timer(180) { applySyntaxHighlight(editor) }.apply { isRepeats = false }
    editor.document.addDocumentListener(object : DocumentListener {
      override fun insertUpdate(event: DocumentEvent) = changed()
      override fun removeUpdate(event: DocumentEvent) = changed()
      override fun changedUpdate(event: DocumentEvent) = Unit
      private fun changed() {
        current.files[key] = editor.text
        refreshLineNumbers(entry)
        updateTabTitle(entry)
        highlightTimer.restart()
        status.text = "Đã sửa $key"
      }
    })
    applySyntaxHighlight(editor)
  }

  private fun activeEditor(): EditorTab? {
    val selected = editorTabs.selectedComponent ?: return null
    return editors.values.firstOrNull { it.editor.parent.parent === selected }
  }

  private fun tabLabel(tab: EditorTab): String =
    (if (tab.editor.text != tab.savedText) "● " else "") + tab.key

  private fun updateTabTitle(tab: EditorTab) {
    val index = editorTabs.indexOfComponent(tab.editor.parent.parent)
    if (index >= 0) editorTabs.setTitleAt(index, tabLabel(tab))
  }

  private fun refreshLineNumbers(tab: EditorTab) {
    val lineCount = maxOf(1, tab.editor.document.defaultRootElement.elementCount)
    val marks = breakpoints[tab.key].orEmpty()
    tab.lineNumbers.text = (1..lineCount).joinToString("\n") { line ->
      (if (line in marks) "● " else "  ") + line
    }
  }

  private fun applySyntaxHighlight(editor: JTextPane) {
    val text = editor.text
    val document = editor.styledDocument
    val normal = SimpleAttributeSet().apply {
      StyleConstants.setForeground(this, Color(0xD6, 0xDE, 0xEB))
    }
    document.setCharacterAttributes(0, text.length, normal, true)
    val patterns = listOf(
      Regex("""(?m)//.*$|\\\\.*?\\\\|\\\\\*[\s\S]*?\*\\\\""") to Color(0x75, 0x9A, 0x72),
      Regex(""""(?:\\\\.|[^"\\\\])*"|'(?:\\\\.|[^'\\\\])*'""") to Color(0xD8, 0xA6, 0x5E),
      Regex("""\b(sta|ssta|iid|ref\*|imp\*|str|int|float|bolean|void|fn|for|repeat|nclean|const|enum|match|when|else|if|return|true|false)\b""") to Color(0x82, 0xAA, 0xFF),
      Regex("""\b\d+(?:\.\d+)?\b""") to Color(0xC3, 0x8D, 0xD9),
    )
    patterns.forEach { (pattern, color) ->
      val attributes = SimpleAttributeSet().apply { StyleConstants.setForeground(this, color) }
      pattern.findAll(text).forEach { match ->
        document.setCharacterAttributes(match.range.first, match.value.length, attributes, false)
      }
    }
  }

  private fun newProject() {
    if (!canSwitchWorkspace()) return
    val chooser = JFileChooser().apply {
      dialogTitle = "Chọn thư mục tạo dự án Sd IDE"
      fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    }
    if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return
    val root = chooser.selectedFile.toPath()
    require(!Files.exists(root) || Files.list(root).use { it.findAny().isEmpty }) {
      "Chỉ tạo dự án mới trong thư mục trống."
    }
    if (!confirmDiscardOrSave()) return
    setWorkspace(DesktopWorkspace.create(root), confirmChanges = false)
  }

  private fun openProject() {
    if (!canSwitchWorkspace()) return
    val chooser = JFileChooser().apply {
      dialogTitle = "Mở thư mục dự án"
      fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    }
    if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
      setWorkspace(DesktopWorkspace.open(chooser.selectedFile.toPath()))
    }
  }

  private fun openFile() {
    if (!canSwitchWorkspace()) return
    val chooser = JFileChooser()
    if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
      val file = chooser.selectedFile.toPath()
      setWorkspace(DesktopWorkspace.openFile(file))
      val relativePath = workspace?.root?.relativize(file.toAbsolutePath().normalize())?.toString()
        ?.replace(File.separatorChar, '/')
      relativePath?.let(::openEditor)
    }
  }

  private fun newFile() {
    val name = JOptionPane.showInputDialog(
      frame,
      "Tên tệp mới (ví dụ: main.sdpp, module.sd, code.sdm, machine.sdme):",
      "Tạo tệp",
      JOptionPane.PLAIN_MESSAGE,
    )?.trim()?.takeIf(String::isNotEmpty) ?: return
    val key = requireNotNull(workspace) { "Mở hoặc tạo dự án trước khi thêm tệp." }.createFile(name)
    refreshFileTree()
    openEditor(key)
    status.text = "Đã tạo $key"
  }

  private fun setEntryFile() {
    val tab = requireNotNull(activeEditor()) { "Chọn tệp trước khi đặt entry." }
    requireNotNull(workspace).selectEntryFile(tab.key)
    status.text = "Entry: ${tab.key}"
    frame.title = "Sd IDE — ${workspace?.name} — Entry: ${tab.key}"
  }

  private fun openCurriculumExample(sampleId: String) {
    if (!canSwitchWorkspace()) return
    val sample = CurriculumExamples.samples.firstOrNull { it.id == sampleId }
      ?: error("Không tìm thấy ví dụ '$sampleId'.")
    if (!confirmDiscardOrSave()) return
    val target = Path.of(
      System.getProperty("user.home"),
      "Documents",
      "Sd IDE",
      "Examples",
      sample.id,
    )
    val example = if (!Files.exists(target)) {
      DesktopWorkspace.create(target, sample)
    } else {
      val existing = DesktopWorkspace.open(target)
      if (existing.files.isNotEmpty()) {
        existing
      } else {
        require(Files.list(target).use {
          !it.anyMatch { child -> child.fileName.toString() != ".sdide_entry" }
        }) {
          "Thư mục ví dụ đã tồn tại và không trống: $target"
        }
        DesktopWorkspace.create(target, sample)
      }
    }
    setWorkspace(example, confirmChanges = false)
  }

  private fun saveActiveFile() {
    val tab = requireNotNull(activeEditor()) { "Chưa có tệp đang mở." }
    requireNotNull(workspace).saveFile(tab.key, tab.editor.text)
    tab.savedText = tab.editor.text
    updateTabTitle(tab)
    status.text = "Đã lưu ${tab.key}"
  }

  private fun saveAll() {
    val current = requireNotNull(workspace) { "Chưa mở dự án." }
    editors.values.forEach { tab ->
      current.saveFile(tab.key, tab.editor.text)
      tab.savedText = tab.editor.text
      updateTabTitle(tab)
    }
    status.text = "Đã lưu ${editors.size} tệp"
  }

  private fun confirmDiscardOrSave(): Boolean {
    val dirty = editors.values.filter { it.editor.text != it.savedText }
    if (dirty.isEmpty()) return true
    val answer = JOptionPane.showConfirmDialog(
      frame,
      "Lưu các thay đổi chưa lưu trước khi đóng/chuyển dự án?",
      "Thay đổi chưa lưu",
      JOptionPane.YES_NO_CANCEL_OPTION,
      JOptionPane.WARNING_MESSAGE,
    )
    return when (answer) {
      JOptionPane.YES_OPTION -> runCatching { saveAll() }.fold({ true }, { showError(it); false })
      JOptionPane.NO_OPTION -> true
      else -> false
    }
  }

  private fun projectFiles(): Pair<String, LinkedHashMap<String, String>> {
    val current = requireNotNull(workspace) { "Chưa mở dự án." }
    val entry = requireNotNull(current.mainFile) { "Đặt tệp chạy chính trong menu Tệp trước." }
    editors.values.forEach { current.files[it.key] = it.editor.text }
    return Path.of(entry).fileName.toString() to current.engineFiles()
  }

  private fun checkProject() {
    val (entry, files) = projectFiles()
    if (entry.endsWith(".sdm", true)) {
      val result = SdMAssembler.assemble(files.getValue(entry))
      showDiagnostics(emptyList(), if (result.program == null) result.error ?: "Lắp ráp SdM thất bại." else "SdM hợp dịch thành công.")
      return
    }
    if (entry.endsWith(".sdme", true)) {
      val result = SdMEAssembler.assemble(files.getValue(entry))
      showDiagnostics(emptyList(), if (result.program == null) result.error ?: "Lắp ráp SdM-E thất bại." else "SdM-E hợp dịch thành công.")
      return
    }
    val result = SdIdeEngine.compileAndCheck(entry, files)
    showDiagnostics(result.diagnostics, if (result.unit != null) "Kiểm tra xong." else "Chương trình chưa hợp lệ.")
  }

  private fun runProject() {
    val (entry, files) = projectFiles()
    if (entry.endsWith(".sdm", true)) {
      val source = files.getValue(entry)
      runInBackground("Đang chạy máy SdM") {
        val assembled = SdMAssembler.assemble(source)
        val program = assembled.program ?: error(assembled.error ?: "Lắp ráp SdM thất bại.")
        val result = SdMVirtualMachine.run(program)
        val text = buildString {
          appendLine("SdM: chạy thành công")
          appendLine("PC=${result.pc} | bước=${result.steps}")
          appendLine("Thanh ghi: ${result.registers.joinToString()}")
          appendLine("Ô nhớ thay đổi: ${result.changedMemory.size}")
          appendLine("Đầu ra: ${result.output.joinToString(" ")}")
        }
        SwingUtilities.invokeLater { appendOutput(text); bottomTabs.selectedIndex = 0 }
      }
      return
    }
    if (entry.endsWith(".sdme", true)) {
      val source = files.getValue(entry)
      runInBackground("Đang chạy máy SdM-E") {
        val assembled = SdMEAssembler.assemble(source)
        val program = assembled.program ?: error(assembled.error ?: "Lắp ráp SdM-E thất bại.")
        val result = SdMEVirtualMachine.run(program)
        val text = buildString {
          appendLine("SdM-E: chạy thành công")
          appendLine("PC=${result.pc} | bước=${result.steps} | chu kỳ=${result.cycles}")
          appendLine("Thanh ghi: ${result.registers.joinToString()}")
          appendLine("Ô nhớ thay đổi: ${result.changedMemory.size}")
          appendLine("Đầu ra: ${result.output.joinToString(" ")}")
        }
        SwingUtilities.invokeLater { appendOutput(text); bottomTabs.selectedIndex = 0 }
      }
      return
    }
    startSdRun(entry, files, debug = false)
  }

  private fun debugProject() {
    val (entry, files) = projectFiles()
    require(!entry.endsWith(".sdm", true) && !entry.endsWith(".sdme", true)) {
      "Gỡ lỗi từng bước hiện hỗ trợ Sd/Sd++; SdM và SdM-E có thể chạy mô phỏng có giới hạn."
    }
    startSdRun(entry, files, debug = true)
  }

  private fun startSdRun(entry: String, files: Map<String, String>, debug: Boolean) {
    stopExecution()
    inputQueue.clear()
    stdinOutput.text = ""
    val entryKey = requireNotNull(workspace?.mainFile)
    val controller = DebugController(
      initialStepMode = debug,
      breakpoints = if (debug) breakpoints[entryKey].orEmpty() else emptySet(),
      onPausedCallback = { snapshot ->
        SwingUtilities.invokeLater {
          debuggerView.text = formatSnapshot(snapshot)
          bottomTabs.selectedIndex = 2
        }
      },
      onOutputCallback = if (debug) {
        { text -> SwingUtilities.invokeLater { appendOutput(text) } }
      } else {
        null
      },
    )
    activeDebugController = controller
    runInBackground(if (debug) "Đang gỡ lỗi $entry" else "Đang chạy $entry") {
      val result = SdIdeEngine.runProgram(
        mainFileName = entry,
        projectFiles = files,
        stdinProvider = object : StdinProvider {
          override fun readNextLine(promptHint: String): String? {
            SwingUtilities.invokeLater {
              bottomTabs.selectedIndex = 4
              stdinOutput.append("$promptHint\n")
              stdinInput.requestFocusInWindow()
            }
            val line = inputQueue.take()
            return line.takeUnless { it == STOP_INPUT }
          }
        },
        fileBridge = FilesystemFileBridge(requireNotNull(workspace).root),
        debugController = controller,
      )
      val details = buildString {
        if (!debug && result.output.isNotEmpty()) append(result.output)
        appendLine()
        appendLine(
          when {
            result.terminatedByUser -> "Đã dừng bởi người dùng."
            result.success -> "Kết thúc (mã ${result.exitCode})."
            else -> "Chương trình thất bại."
          },
        )
        append(result.diagnostics.joinToString("\n") { it.format() })
      }
      SwingUtilities.invokeLater {
        if (activeDebugController === controller) activeDebugController = null
        appendOutput(details.trimEnd() + "\n")
        showDiagnostics(
          result.diagnostics,
          when {
            result.terminatedByUser -> "Đã dừng bởi người dùng."
            result.success -> "Chạy xong."
            else -> "Chạy thất bại."
          },
        )
      }
    }
  }

  private fun debugStep() {
    requireNotNull(activeDebugController) { "Bắt đầu Gỡ lỗi trước khi dùng Bước tiếp." }
      .sendCommand(DebugCommand.STEP_INTO)
  }

  private fun debugContinue() {
    requireNotNull(activeDebugController) { "Bắt đầu Gỡ lỗi trước khi dùng Tiếp tục." }
      .sendCommand(DebugCommand.CONTINUE)
  }

  private fun stopExecution() {
    if (running) stopRequested.set(true)
    activeDebugController?.sendCommand(DebugCommand.STOP)
    activeDebugController = null
    inputQueue.offer(STOP_INPUT)
    activeProcess?.let { process ->
      process.toHandle().descendants().forEach { child -> child.destroyForcibly() }
      process.destroyForcibly()
    }
    status.text = "Đã gửi yêu cầu dừng"
  }

  private fun showDiagnostics(diagnostics: List<SdDiagnostic>, summary: String) {
    problems.text = buildString {
      appendLine(summary)
      if (diagnostics.isEmpty()) appendLine("Không có lỗi hoặc cảnh báo.")
      diagnostics.forEach { appendLine(it.format()) }
    }
    bottomTabs.selectedIndex = 1
    status.text = summary
  }

  private fun buildCProgram() {
    val (entry, files) = projectFiles()
    require(!entry.endsWith(".sdm", true) && !entry.endsWith(".sdme", true)) {
      "C99 transpiler áp dụng cho Sd/Sd++; mã SdM/SdM-E chạy trên máy ảo riêng."
    }
    val root = requireNotNull(workspace).root
    runInBackground("Đang biên dịch C99") {
      val compiled = SdIdeEngine.compileAndCheck(entry, files)
      if (compiled.unit == null || compiled.hasErrors) {
        SwingUtilities.invokeLater { showDiagnostics(compiled.diagnostics, "Không thể biên dịch C99.") }
        return@runInBackground
      }
      val source = compiled.cSourceCode ?: error(compiled.cExportIssue ?: "Chương trình chưa có đầu ra C99.")
      val buildDirectory = root.resolve("build/sdide-native")
      Files.createDirectories(buildDirectory)
      val cFile = buildDirectory.resolve("main.c")
      Files.writeString(cFile, source)
      val compiler = detectCCompiler()
        ?: error("Không tìm thấy clang hoặc gcc. Cài LLVM/Clang hoặc MinGW-w64 GCC, mở lại Sd IDE rồi thử lại.")
      val executable = buildDirectory.resolve(if (isWindows()) "main.exe" else "main")
      val compilerArgs = mutableListOf(compiler, "-std=c99", "-O2", cFile.toString(), "-o", executable.toString())
      if (!isWindows()) compilerArgs += "-lm"
      val result = runExternal(
        compilerArgs,
        root,
        timeoutSeconds = 120,
      )
      require(result.exitCode == 0) {
        "C compiler thoát với mã ${result.exitCode}:\n${result.output}"
      }
      generatedExecutable = executable
      SwingUtilities.invokeLater {
        appendOutput("Build thành công: $executable\n${result.output}")
        bottomTabs.selectedIndex = 0
        status.text = "Đã build native executable"
      }
    }
  }

  private fun runNativeProgram() {
    val executable = requireNotNull(generatedExecutable) { "Hãy build chương trình native trước." }
    require(Files.isRegularFile(executable)) { "Không tìm thấy chương trình đã build: $executable" }
    runInBackground("Đang chạy native executable") {
      val result = runExternal(listOf(executable.toString()), requireNotNull(workspace).root, timeoutSeconds = 120)
      SwingUtilities.invokeLater {
        appendOutput("Native exit code ${result.exitCode}\n${result.output}\n")
        bottomTabs.selectedIndex = 0
      }
    }
  }

  private fun detectCCompiler(): String? {
    val candidates = if (isWindows()) listOf("clang", "gcc") else listOf("clang", "gcc", "cc")
    return candidates.firstOrNull { candidate ->
      val finder = if (isWindows()) listOf("where.exe", candidate) else listOf("/bin/sh", "-lc", "command -v $candidate")
      runCatching { runExternal(finder, requireNotNull(workspace).root, timeoutSeconds = 5).exitCode == 0 }
        .getOrDefault(false)
    }
  }

  private fun executeTerminalCommand() {
    val command = terminalInput.text.trim()
    if (command.isEmpty()) return
    terminalInput.text = ""
    terminalOutput.append("> $command\n")
    bottomTabs.selectedIndex = 3
    runInBackground("Đang chạy lệnh terminal") {
      val args = if (isWindows()) {
        listOf("cmd.exe", "/d", "/s", "/c", command)
      } else {
        listOf("/bin/sh", "-lc", command)
      }
      val result = runExternal(args, requireNotNull(workspace).root, timeoutSeconds = 120)
      SwingUtilities.invokeLater {
        terminalOutput.append(result.output)
        terminalOutput.append("\n[exit ${result.exitCode}]\n")
        terminalOutput.caretPosition = terminalOutput.document.length
      }
    }
  }

  private fun runGit(arguments: List<String>, label: String) {
    val root = requireNotNull(workspace) { "Mở dự án trước khi dùng Git." }.root
    runInBackground(label) {
      val result = runExternal(listOf("git") + arguments, root, timeoutSeconds = 30)
      SwingUtilities.invokeLater {
        appendOutput("$label (exit ${result.exitCode})\n${result.output}\n")
        bottomTabs.selectedIndex = 0
      }
    }
  }

  private fun gitCommit() {
    val message = JOptionPane.showInputDialog(frame, "Nội dung commit:", "Git commit", JOptionPane.PLAIN_MESSAGE)
      ?.trim()?.takeIf(String::isNotEmpty) ?: return
    val root = requireNotNull(workspace) { "Mở dự án trước khi dùng Git." }.root
    runInBackground("Git stage và commit") {
      val committed = runExternal(listOf("git", "commit", "-m", message), root, timeoutSeconds = 60)
      SwingUtilities.invokeLater {
        appendOutput("Git commit (exit ${committed.exitCode})\n${committed.output}\n")
        bottomTabs.selectedIndex = 0
      }
      require(committed.exitCode == 0) {
        "Git commit thất bại. Hãy stage các tệp muốn commit bằng Git hoặc terminal; xem đầu ra ở tab Đầu ra."
      }
    }
  }

  private fun gitStageAll() {
    val approved = JOptionPane.showConfirmDialog(
      frame,
      "Git sẽ stage tất cả thay đổi trong thư mục dự án, kể cả tệp chưa được theo dõi. " +
        "Hãy kiểm tra git status trước để tránh đưa tệp riêng tư vào commit.",
      "Stage tất cả thay đổi",
      JOptionPane.YES_NO_OPTION,
      JOptionPane.WARNING_MESSAGE,
    )
    if (approved != JOptionPane.YES_OPTION) return
    runGit(listOf("add", "-A"), "Git stage all")
  }

  private data class ProcessResult(val exitCode: Int, val output: String)

  private fun runExternal(command: List<String>, directory: Path, timeoutSeconds: Long): ProcessResult {
    check(!stopRequested.get()) { "Đã dừng." }
    val process = ProcessBuilder(command)
      .directory(directory.toFile())
      .redirectErrorStream(true)
      .start()
    activeProcess = process
    try {
      val captured = StringBuilder()
      val outputTruncated = java.util.concurrent.atomic.AtomicBoolean(false)
      val reader = thread(isDaemon = true, name = "sdide-process-output") {
        BufferedReader(InputStreamReader(process.inputStream, Charsets.UTF_8)).useLines { lines ->
          lines.forEach { line ->
            synchronized(captured) {
              val remaining = MAX_PROCESS_OUTPUT - captured.length
              if (remaining > 0) {
                val boundedLine = line.take(remaining)
                captured.append(boundedLine)
                if (boundedLine.length < line.length || remaining <= line.length) outputTruncated.set(true)
                if (captured.length < MAX_PROCESS_OUTPUT) captured.append('\n')
              } else {
                outputTruncated.set(true)
              }
            }
          }
        }
      }
      if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
        process.toHandle().descendants().forEach { child -> child.destroyForcibly() }
        process.destroyForcibly()
        process.waitFor(5, TimeUnit.SECONDS)
        reader.join(1000)
        throw IllegalStateException("Lệnh vượt quá giới hạn ${timeoutSeconds}s: ${command.first()}")
      }
      reader.join(2000)
      val text = synchronized(captured) { captured.toString() } +
        if (outputTruncated.get()) "\n[Đầu ra đã bị cắt ở giới hạn 1 MB.]" else ""
      return ProcessResult(process.exitValue(), text)
    } finally {
      if (activeProcess === process) activeProcess = null
    }
  }

  private fun runInBackground(label: String, task: () -> Unit) {
    check(!running) { "Một tác vụ đang chạy; dừng hoặc chờ tác vụ đó xong." }
    stopRequested.set(false)
    running = true
    status.text = label
    thread(isDaemon = true, name = "sdide-task") {
      runCatching(task).onFailure { error ->
        SwingUtilities.invokeLater {
          if (!stopRequested.get()) {
            showError(error)
            status.text = "Tác vụ thất bại"
          }
        }
      }
      SwingUtilities.invokeLater {
        running = false
        status.text = if (stopRequested.get()) "Đã dừng" else if (status.text == label) "Sẵn sàng" else status.text
        stopRequested.set(false)
      }
    }
  }

  private fun findInFile() {
    val tab = requireNotNull(activeEditor()) { "Chọn tệp cần tìm." }
    val query = JOptionPane.showInputDialog(frame, "Từ cần tìm:", "Tìm trong tệp", JOptionPane.PLAIN_MESSAGE)
      ?.takeIf(String::isNotEmpty) ?: return
    val start = tab.editor.selectionEnd.coerceIn(0, tab.editor.document.length)
    val found = tab.editor.text.indexOf(query, start).takeIf { it >= 0 }
      ?: tab.editor.text.indexOf(query)
    if (found >= 0) {
      tab.editor.select(found, found + query.length)
      tab.editor.requestFocusInWindow()
      status.text = "Tìm thấy '$query'"
    } else {
      status.text = "Không tìm thấy '$query'"
    }
  }

  private fun toggleBreakpoint() {
    val tab = requireNotNull(activeEditor()) { "Chọn tệp trước khi đặt breakpoint." }
    val line = tab.editor.document.defaultRootElement.getElementIndex(tab.editor.caretPosition) + 1
    val marks = breakpoints.getOrPut(tab.key) { mutableSetOf() }
    if (!marks.add(line)) marks.remove(line)
    refreshLineNumbers(tab)
    status.text = if (line in marks) "Breakpoint dòng $line" else "Đã bỏ breakpoint dòng $line"
  }

  private fun showCommandPalette() {
    val dialog = javax.swing.JDialog(frame, "Bảng lệnh", true)
    val search = JTextField()
    val model = DefaultListModel<DesktopCommand>()
    val list = JList(model)
    list.selectionMode = ListSelectionModel.SINGLE_SELECTION
    list.setCellRenderer { _, value, _, _, _ ->
      javax.swing.JLabel("${value.title}${value.key?.let { "    [$it]" } ?: ""}").apply {
        font = Font(Font.SANS_SERIF, Font.PLAIN, 14)
      }
    }
    fun update() {
      model.clear()
      commands.values.filter { it.title.contains(search.text, ignoreCase = true) }
        .forEach(model::addElement)
      if (!model.isEmpty) list.selectedIndex = 0
    }
    search.document.addDocumentListener(object : DocumentListener {
      override fun insertUpdate(event: DocumentEvent) = update()
      override fun removeUpdate(event: DocumentEvent) = update()
      override fun changedUpdate(event: DocumentEvent) = update()
    })
    update()
    fun invokeSelected() {
      list.selectedValue?.let { command ->
        dialog.dispose()
        runCatching(command.action).onFailure(::showError)
      }
    }
    list.addKeyListener(object : KeyAdapter() {
      override fun keyPressed(event: KeyEvent) {
        if (event.keyCode == KeyEvent.VK_ENTER) invokeSelected()
      }
    })
    search.addKeyListener(object : KeyAdapter() {
      override fun keyPressed(event: KeyEvent) {
        when (event.keyCode) {
          KeyEvent.VK_DOWN -> list.requestFocusInWindow()
          KeyEvent.VK_ENTER -> invokeSelected()
          KeyEvent.VK_ESCAPE -> dialog.dispose()
        }
      }
    })
    dialog.layout = BorderLayout(8, 8)
    dialog.add(search, BorderLayout.NORTH)
    dialog.add(JScrollPane(list), BorderLayout.CENTER)
    dialog.setSize(520, 440)
    dialog.setLocationRelativeTo(frame)
    dialog.isVisible = true
  }

  private fun customizeShortcuts() {
    val dialog = javax.swing.JDialog(frame, "Tùy chỉnh phím tắt", true)
    val panel = JPanel(GridLayout(0, 2, 8, 6))
    val fields = LinkedHashMap<DesktopCommand, JTextField>()
    commands.values.forEach { command ->
      panel.add(javax.swing.JLabel(command.title))
      val field = JTextField(command.key?.toString().orEmpty(), 18)
      field.toolTipText = "Nhấn phím hoặc tổ hợp phím muốn gán; để trống nếu không dùng."
      field.addKeyListener(object : KeyAdapter() {
        override fun keyPressed(event: KeyEvent) {
          if (event.keyCode == KeyEvent.VK_BACK_SPACE || event.keyCode == KeyEvent.VK_DELETE) {
            field.text = ""
          } else {
            val modifiers = event.modifiersEx and (
              InputEvent.CTRL_DOWN_MASK or InputEvent.SHIFT_DOWN_MASK or
                InputEvent.ALT_DOWN_MASK or InputEvent.META_DOWN_MASK
              )
            if (modifiers != 0 || event.keyCode in KeyEvent.VK_F1..KeyEvent.VK_F24) {
              field.text = KeyStroke.getKeyStroke(event.keyCode, modifiers).toString()
            }
          }
          event.consume()
        }
      })
      fields[command] = field
      panel.add(field)
    }
    val buttons = JPanel()
    buttons.add(javax.swing.JButton("Lưu").apply {
      addActionListener {
        val requested = fields.mapNotNull { (command, field) ->
          field.text.trim().takeIf(String::isNotEmpty)?.let { command to KeyStroke.getKeyStroke(it) }
        }
        val invalid = requested.any { it.second == null } ||
          requested.map { it.second }.distinct().size != requested.size
        if (invalid) {
          showError(IllegalArgumentException("Phím tắt không hợp lệ hoặc bị trùng."))
          return@addActionListener
        }
        fields.forEach { (command, field) ->
          command.key = field.text.trim().takeIf(String::isNotEmpty)?.let(KeyStroke::getKeyStroke)
          if (command.key == command.defaultKey) preferences.remove("shortcut.${command.id}")
          else command.key?.let { preferences.put("shortcut.${command.id}", it.toString()) }
            ?: preferences.put("shortcut.${command.id}", "")
        }
        installShortcuts()
        dialog.dispose()
      }
    })
    buttons.add(javax.swing.JButton("Hủy").apply { addActionListener { dialog.dispose() } })
    dialog.layout = BorderLayout(8, 8)
    dialog.add(JScrollPane(panel), BorderLayout.CENTER)
    dialog.add(buttons, BorderLayout.SOUTH)
    dialog.setSize(680, 620)
    dialog.setLocationRelativeTo(frame)
    dialog.isVisible = true
  }

  private fun appendOutput(text: String) {
    output.append(text)
    output.caretPosition = output.document.length
  }

  private fun canSwitchWorkspace(): Boolean {
    if (!running) return true
    showError(IllegalStateException("Dừng tác vụ hiện tại trước khi chuyển dự án."))
    return false
  }

  private fun formatSnapshot(snapshot: DebugSnapshot): String = buildString {
    appendLine("Tạm dừng tại ${snapshot.fileName ?: "?"}:${snapshot.line}")
    appendLine()
    appendLine("Call stack")
    snapshot.callStack.forEach { appendLine("  ${it.name}:${it.line}") }
    appendLine()
    appendLine("Biến cục bộ / toàn cục")
    (snapshot.callStack.flatMap { it.locals } + snapshot.globals).forEach {
      appendLine("  ${it.type} ${it.name} = ${it.value}")
    }
    appendLine()
    appendLine("Heap")
    snapshot.heapBlocks.forEach { appendLine("  ${it.addressHex} (${it.sizeSlots} ô): ${it.preview}") }
    appendLine()
    appendLine("Thanh ghi")
    snapshot.registers.forEach { appendLine("  ${it.name} = ${it.value}${if (it.active) "" else " (inactive)"}") }
  }

  private fun showError(error: Throwable) {
    val message = error.message ?: error.javaClass.simpleName
    status.text = "Lỗi: $message"
    JOptionPane.showMessageDialog(frame, message, "Sd IDE", JOptionPane.ERROR_MESSAGE)
  }

  private fun isWindows(): Boolean = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)

  private class FilesystemFileBridge(private val root: Path) : WorkspaceFileBridge {
    override fun writeFile(name: String, content: String) {
      val target = safeTarget(root.resolve("data"), name)
      Files.createDirectories(target.parent)
      Files.writeString(target, content)
    }

    override fun readFile(name: String): String? {
      val dataFile = safeTarget(root.resolve("data"), name)
      if (Files.isRegularFile(dataFile)) return Files.readString(dataFile)
      val projectFile = safeTarget(root, name)
      return projectFile.takeIf { Files.isRegularFile(it) }?.let { Files.readString(it) }
    }

    private fun safeTarget(base: Path, name: String): Path {
      val target = base.resolve(name.replace('\\', '/')).normalize()
      require(target.startsWith(base.normalize())) { "Đường dẫn file bridge nằm ngoài dự án." }
      return target
    }
  }

  companion object {
    private const val STOP_INPUT = "\u0000SDIDE_STOP"
    private const val MAX_PROCESS_OUTPUT = 1_000_000
  }
}
