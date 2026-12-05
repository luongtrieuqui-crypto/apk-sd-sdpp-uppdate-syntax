package com.example.sdide.engine

object SdRegisterNames {
  val builtIns = setOf("0Ax", "0Bx", "0Cx", "0Dx")

  private val customNamePattern = Regex("0[A-Za-z][A-Za-z0-9_]{0,30}x")
  private val indexedNamePattern = Regex("[A-Za-z][A-Za-z0-9_]{0,30}_x[0-9]+")

  fun isValid(name: String): Boolean =
    name in builtIns || customNamePattern.matches(name) || indexedNamePattern.matches(name)
}
