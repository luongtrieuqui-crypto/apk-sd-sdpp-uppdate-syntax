package com.example.sdide.desktop

import java.nio.file.Path
import javax.swing.SwingUtilities
import javax.swing.UIManager

fun main(args: Array<String>) {
  SwingUtilities.invokeLater {
    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
      .onFailure { System.err.println("Không thể dùng giao diện Windows mặc định: ${it.message}") }
    val workbench = DesktopWorkbench()
    if (args.isNotEmpty()) {
      workbench.openPath(Path.of(args.first()))
    } else {
      workbench.openStartupWorkspace()
    }
    workbench.show()
  }
}
