package com.example.sdide.engine

enum class SdTarget(val label: String) {
  C99("C99"),
}

data class SdBackendOutput(
  val target: SdTarget,
  val source: String,
  val isNativeExecutable: Boolean = false,
)

object SdBackendGenerator {
  fun generate(target: SdTarget, cSource: String?): SdBackendOutput {
    val source = cSource ?: ""
    return SdBackendOutput(target, source)
  }
}
