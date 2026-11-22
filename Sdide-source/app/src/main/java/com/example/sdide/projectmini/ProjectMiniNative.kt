package com.example.sdide.projectmini

object ProjectMiniNative {
  init {
    System.loadLibrary("project_mini")
  }

  @JvmStatic
  external fun runDemo(): String

  @JvmStatic
  external fun getSummary(): String

  @JvmStatic
  external fun runProject(root: String): String
}
