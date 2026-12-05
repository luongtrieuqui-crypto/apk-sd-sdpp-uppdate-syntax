package com.example.sdide.engine

data class CompilationOutcome(
  val unit: SdCompilationUnit?,
  val externalPrograms: Map<String, ProgramNode>,
  val diagnostics: List<SdDiagnostic>,
  val cSourceCode: String?,
  val cExportIssue: String? = null,
  val foreignSources: Map<String, String> = emptyMap(),
) {
  val hasErrors: Boolean get() = diagnostics.any { it.severity == DiagnosticSeverity.ERROR }
}

data class IdeRunResult(
  val success: Boolean,
  val output: String,
  val exitCode: Long,
  val diagnostics: List<SdDiagnostic>,
  val finalSnapshot: DebugSnapshot?,
  val cSourceCode: String?,
  val drawCommands: List<DrawRectCmd> = emptyList(),
  val terminatedByUser: Boolean = false,
  val cExportIssue: String? = null,
  val foreignSources: Map<String, String> = emptyMap(),
)

object SdIdeEngine {

  private fun strictDiagnostics(diagnostics: List<SdDiagnostic>): List<SdDiagnostic> =
    diagnostics.distinct().map { diagnostic ->
      if (diagnostic.severity == DiagnosticSeverity.WARNING && diagnostic.code != "W309") {
        diagnostic.copy(
          severity = DiagnosticSeverity.ERROR,
          message = "cảnh báo bị từ chối ở chế độ nghiêm ngặt: ${diagnostic.message}",
        )
      } else {
        diagnostic
      }
    }

  fun compileNative(
    mainFileName: String,
    projectFiles: Map<String, String>,
  ): Pair<SdNativeModule?, List<SdDiagnostic>> {
    val compiled = compileAndCheck(mainFileName, projectFiles)
    if (compiled.unit == null || compiled.hasErrors) {
      return null to compiled.diagnostics
    }
    return SdNativeCompiler.compile(compiled.unit, mainFileName) to compiled.diagnostics
  }

  fun compileMachineCode(
    mainFileName: String,
    projectFiles: Map<String, String>,
    target: SdMachineTarget,
  ): Pair<SdMachineCodeCompileResult?, List<SdDiagnostic>> {
    val compiled = compileAndCheck(mainFileName, projectFiles)
    if (compiled.unit == null || compiled.hasErrors) {
      return null to compiled.diagnostics
    }
    return SdMachineCodeCompiler.compile(compiled.unit, target) to compiled.diagnostics
  }

  fun compileAndCheck(
    mainFileName: String,
    projectFiles: Map<String, String>,
  ): CompilationOutcome =
    compileAndCheckInternal(mainFileName, projectFiles, strictWarnings = true)

  private fun compileAndCheckInternal(
    mainFileName: String,
    projectFiles: Map<String, String>,
    strictWarnings: Boolean,
  ): CompilationOutcome {
    val source = projectFiles[mainFileName] ?: ""
    val warnings = mutableListOf<SdDiagnostic>()
    var foreignSources: Map<String, String> = emptyMap()
    return try {
      val prepared = SdForeignCodeExtractor.prepare(source, mainFileName)
      val lexRes = prepared.lexResult
      warnings.addAll(lexRes.warnings)
      foreignSources = SdForeignSourceGenerator.sources(prepared.foreignBlocks)

      val parser = SdParser(
        tokens = lexRes.tokens,
        fileName = mainFileName,
        isSdAll = mainFileName.endsWith(".sdall", ignoreCase = true),
        isExplicitSdppExt = mainFileName.endsWith(".sdpp", ignoreCase = true),
        externalFiles = projectFiles,
        initialWarnings = warnings,
        foreignCodeBlocks = prepared.foreignBlocks,
      )
      val unit = parser.parseCompilationUnit()

      val analyzer = SdSemanticAnalyzer(mainFileName, parser.importedUnits)
      val semWarnings = analyzer.analyze(unit)
      warnings.addAll(semWarnings)

      val hasLenientProgram = when (unit) {
        is SdCompilationUnit.SingleProgram -> unit.program.executionMode == SdExecutionMode.LENIENT
        is SdCompilationUnit.SdAllProgram -> unit.compartments.any {
          it.program.executionMode == SdExecutionMode.LENIENT
        }
      }
      val diagnostics = if (strictWarnings && !hasLenientProgram) strictDiagnostics(warnings) else warnings
      val shouldBlock = diagnostics.any { it.severity == DiagnosticSeverity.ERROR }
      if (shouldBlock) {
        return CompilationOutcome(
          unit = null,
          externalPrograms = emptyMap(),
          diagnostics = diagnostics,
          cSourceCode = null,
          foreignSources = foreignSources,
        )
      }

      val cCode = try {
        SdCToTranspiler().transpile(unit)
      } catch (e: SdCExportException) {
        return CompilationOutcome(
          unit = unit,
          externalPrograms = parser.importedUnits,
          diagnostics = diagnostics,
          cSourceCode = null,
          cExportIssue = e.message,
          foreignSources = foreignSources,
        )
      }
      CompilationOutcome(
        unit = unit,
        externalPrograms = parser.importedUnits,
        diagnostics = diagnostics,
        cSourceCode = cCode,
        foreignSources = foreignSources,
      )
    } catch (e: SdCompileException) {
      val diagnostics = if (strictWarnings) {
        strictDiagnostics(warnings + e.diagnostic)
      } else {
        warnings + e.diagnostic
      }
      CompilationOutcome(
        unit = null,
        externalPrograms = emptyMap(),
        diagnostics = diagnostics,
        cSourceCode = null,
        foreignSources = foreignSources,
      )
    }
  }

  fun runProgram(
    mainFileName: String,
    projectFiles: Map<String, String>,
    stdinProvider: StdinProvider = QueueStdinProvider(emptyList()),
    fileBridge: WorkspaceFileBridge = InMemoryFileBridge(),
    debugController: DebugController? = null,
  ): IdeRunResult {
    val compiled = compileAndCheckInternal(mainFileName, projectFiles, strictWarnings = false)
    if (compiled.unit == null || compiled.hasErrors) {
      return IdeRunResult(
        success = false,
        output = "",
        exitCode = -1,
        diagnostics = compiled.diagnostics,
        finalSnapshot = null,
        cSourceCode = compiled.cSourceCode,
        cExportIssue = compiled.cExportIssue,
        foreignSources = compiled.foreignSources,
      )
    }

    val allDiags = compiled.diagnostics.toMutableList()
    val interp = SdInterpreter(
      externalPrograms = compiled.externalPrograms,
      stdinProvider = stdinProvider,
      fileBridge = fileBridge,
      debugController = debugController,
      mainFileName = mainFileName,
    )
    return try {
      val outcome = interp.execute(compiled.unit)
      allDiags.addAll(outcome.warnings)
      IdeRunResult(
        success = true,
        output = outcome.output,
        exitCode = outcome.exitCode,
        diagnostics = allDiags.distinct(),
        finalSnapshot = outcome.finalSnapshot,
        cSourceCode = compiled.cSourceCode,
        drawCommands = outcome.drawCommands,
        terminatedByUser = outcome.terminatedByUser,
        cExportIssue = compiled.cExportIssue,
        foreignSources = compiled.foreignSources,
      )
    } catch (e: SdRuntimeException) {
      allDiags.add(e.diagnostic)
      IdeRunResult(
        success = false,
        output = interp.currentOutput(),
        exitCode = -1,
        diagnostics = allDiags.distinct(),
        finalSnapshot = null,
        cSourceCode = compiled.cSourceCode,
        cExportIssue = compiled.cExportIssue,
        foreignSources = compiled.foreignSources,
      )
    } catch (e: SdCompileException) {
      allDiags.add(e.diagnostic)
      IdeRunResult(
        success = false,
        output = interp.currentOutput(),
        exitCode = -1,
        diagnostics = allDiags.distinct(),
        finalSnapshot = null,
        cSourceCode = compiled.cSourceCode,
        cExportIssue = compiled.cExportIssue,
        foreignSources = compiled.foreignSources,
      )
    }
  }
}
