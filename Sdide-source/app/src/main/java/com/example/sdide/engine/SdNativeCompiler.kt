package com.example.sdide.engine

data class SdNativeInstruction(
  val opcode: String,
  val operands: List<String>,
  val line: Int,
) {
  fun text(): String = (listOf(opcode) + operands).joinToString(" ")
}

data class SdNativeModule(
  val name: String,
  val instructions: List<SdNativeInstruction>,
) {
  fun disassemble(): String = buildString {
    appendLine("; Sd/Sd++ Native IR v1")
    appendLine("; Generated directly from the Sd AST - no C dependency")
    appendLine(".module $name")
    instructions.forEachIndexed { index, instruction ->
      append(String.format("%04X", index))
      append("  ")
      append(instruction.text())
      append("  ; line ")
      appendLine(instruction.line)
    }
  }

  fun wordCode(): String = buildString {
    instructions.forEachIndexed { index, instruction ->
      append(index.toString().padStart(4, '0'))
      append(':')
      append(instruction.opcode)
      if (instruction.operands.isNotEmpty()) append('|')
      append(instruction.operands.joinToString("|"))
      append('\n')
    }
  }
}

object SdNativeCompiler {
  fun compile(unit: SdCompilationUnit, entryName: String): SdNativeModule {
    val instructions = mutableListOf<SdNativeInstruction>()
    instructions.add(SdNativeInstruction("CONST", listOf("TEXT", "\"SdNativeIR-v1\""), 1))
    instructions.add(SdNativeInstruction("ENTRY", listOf(entryName), 1))

    val programs = when (unit) {
      is SdCompilationUnit.SingleProgram -> listOf(unit.program)
      is SdCompilationUnit.SdAllProgram -> unit.compartments
        .filter { it.switch != CompartmentSwitch.OFF && it.switch != CompartmentSwitch.PAUSE }
        .map { it.program }
    }

    programs.forEachIndexed { programIndex, program ->
      instructions.add(SdNativeInstruction("PROGRAM", listOf(programIndex.toString()), program.mainPos.line))
      if (program.isSdpp) instructions.add(SdNativeInstruction("MODE", listOf("SDPP"), program.mainPos.line))
      else instructions.add(SdNativeInstruction("MODE", listOf("SD"), program.mainPos.line))

      program.imports.forEach { imp ->
        instructions.add(SdNativeInstruction("IMPORT", listOf(imp.name), imp.pos.line))
      }
      program.globals.forEach { global ->
        instructions.add(SdNativeInstruction("GLOBAL", listOf(global.name, global.type?.toString() ?: "unknown"), global.pos.line))
      }
      program.structs.forEach { struct ->
        instructions.add(SdNativeInstruction("STRUCT", listOf(struct.name, struct.fields.size.toString()), struct.pos.line))
      }
      program.functions.forEach { fn ->
        instructions.add(SdNativeInstruction("FUNC", listOf(fn.name, fn.params.size.toString(), fn.returnTypeName), fn.pos.line))
        emitStatements(fn.body, instructions)
        instructions.add(SdNativeInstruction("RET", listOf(fn.returnTypeName), fn.pos.line))
      }
      program.voids.forEach { void ->
        instructions.add(SdNativeInstruction("VOID", listOf(void.name, void.params.size.toString()), void.pos.line))
        emitStatements(void.body, instructions)
        instructions.add(SdNativeInstruction("END", listOf(void.name), void.pos.line))
      }
      emitStatements(program.mainBody, instructions)
      instructions.add(SdNativeInstruction("HALT", listOf("0"), program.mainPos.line))
    }
    return SdNativeModule(entryName, instructions)
  }

  private fun emitStatements(statements: List<Stmt>, output: MutableList<SdNativeInstruction>) {
    statements.forEach { emitStatement(it, output) }
  }

  private fun emitStatement(statement: Stmt, output: MutableList<SdNativeInstruction>) {
    when (statement) {
      is Stmt.VarDeclStmt -> output.add(SdNativeInstruction("LOCAL", listOf(statement.name, statement.typeName), statement.pos.line))
      is Stmt.AssignStmt -> output.add(SdNativeInstruction("STORE", listOf(expr(statement.target), expr(statement.value)), statement.pos.line))
      is Stmt.IncDecStmt -> output.add(SdNativeInstruction(if (statement.isIncrement) "INC" else "DEC", listOf(expr(statement.target)), statement.pos.line))
      is Stmt.PriStmt -> output.add(SdNativeInstruction("PRINT", listOf(expr(statement.expr)), statement.pos.line))
      is Stmt.IptStmt -> output.add(SdNativeInstruction("INPUT", listOf(expr(statement.target)), statement.pos.line))
      is Stmt.CallStmt -> output.add(SdNativeInstruction("CALL", listOf(expr(statement.call)), statement.pos.line))
      is Stmt.RefStmt -> output.add(SdNativeInstruction("RETURN", listOf(expr(statement.value)), statement.pos.line))
      is Stmt.FixedAddrSimStmt -> output.add(SdNativeInstruction("ADDR", listOf(statement.name, "0x" + statement.addr.toString(16).uppercase()), statement.pos.line))
      is Stmt.BrkStmt -> output.add(SdNativeInstruction("BREAK", emptyList(), statement.pos.line))
      is Stmt.NxtStmt -> output.add(SdNativeInstruction("CONTINUE", emptyList(), statement.pos.line))
      is Stmt.RepeatControlStmt -> output.add(
        SdNativeInstruction(
          if (statement.isStop) "REPEAT_STOP" else "REPEAT_CONTINUE",
          listOf(statement.condition?.let(::expr) ?: "true"),
          statement.pos.line,
        )
      )
      is Stmt.ModeStmt -> output.add(SdNativeInstruction("MODE", listOf(statement.mode.name), statement.pos.line))
      is Stmt.ForceTransferStmt -> output.add(SdNativeInstruction("FORCE_TRANSFER", listOf("float", "int"), statement.pos.line))
      is Stmt.AssertStmt -> output.add(SdNativeInstruction("ASSERT", listOf(expr(statement.condition)), statement.pos.line))
      is Stmt.ResultStmt -> output.add(SdNativeInstruction("RESULT", listOf(statement.name, expr(statement.expression)), statement.pos.line))
      is Stmt.EnumDeclStmt -> output.add(SdNativeInstruction("ENUM", listOf(statement.name, statement.variants.joinToString(",")), statement.pos.line))
      is Stmt.MatchStmt -> {
        output.add(SdNativeInstruction("MATCH_BEGIN", listOf(expr(statement.value)), statement.pos.line))
        statement.branches.forEach { branch ->
          output.add(SdNativeInstruction("MATCH_CASE", listOf(branch.value?.let(::expr) ?: "else"), branch.pos.line))
          emitStatements(branch.body, output)
        }
        output.add(SdNativeInstruction("MATCH_END", emptyList(), statement.pos.line))
      }
      is Stmt.NcleanStmt -> {
        output.add(SdNativeInstruction("NCLEAN_BEGIN", listOf(statement.allocations.joinToString(",") { it.name }), statement.pos.line))
        emitStatements(statement.body, output)
        output.add(SdNativeInstruction("NCLEAN_END", listOf(statement.cleanupNames.joinToString(",")), statement.pos.line))
      }
      is Stmt.BoleanStmt -> {
        statement.branches.forEachIndexed { index, branch ->
          val cond = branch.condition?.let(::expr) ?: "true"
          output.add(SdNativeInstruction("BRANCH", listOf(index.toString(), cond), branch.pos.line))
          emitStatements(branch.body, output)
          output.add(SdNativeInstruction("ENDBRANCH", listOf(index.toString()), branch.pos.line))
        }
      }
      is Stmt.ForStmt -> {
        output.add(SdNativeInstruction("FOR_BEGIN", listOf(statement.initVarName, expr(statement.initExpr), expr(statement.condition)), statement.pos.line))
        emitStatements(statement.body, output)
        output.add(SdNativeInstruction("FOR_STEP", listOf(statementStmt(statement.stepStmt)), statement.pos.line))
      }
      is Stmt.WhileStmt -> {
        output.add(SdNativeInstruction("WHILE_BEGIN", listOf(expr(statement.condition)), statement.pos.line))
        emitStatements(statement.body, output)
        output.add(SdNativeInstruction("WHILE_END", emptyList(), statement.pos.line))
      }
      is Stmt.RepeatStmt -> {
        output.add(
          SdNativeInstruction(
            "REPEAT_BEGIN",
            listOf(statement.mode.name, expr(statement.bound), statement.condition?.let(::expr) ?: ""),
            statement.pos.line,
          )
        )
        emitStatements(statement.body, output)
        output.add(SdNativeInstruction("REPEAT_END", listOf(statement.mode.name), statement.pos.line))
      }
      is Stmt.SbStmt -> {
        output.add(SdNativeInstruction("SELECT_BEGIN", listOf(statement.targetVar), statement.pos.line))
        statement.branches.forEach { branch ->
          val action = branch.action.name
          val cond = branch.condition?.let(::expr) ?: "remaining"
          output.add(SdNativeInstruction("SELECT_CASE", listOf(cond, action), branch.pos.line))
          emitStatements(branch.body, output)
        }
        output.add(SdNativeInstruction("SELECT_END", emptyList(), statement.pos.line))
      }
      is Stmt.SbFlushStmt -> output.add(SdNativeInstruction("FLUSH", emptyList(), statement.pos.line))
      is Stmt.HardHaltStmt -> output.add(SdNativeInstruction("HALT", listOf("E409"), statement.pos.line))
      is Stmt.FreeStmt -> output.add(SdNativeInstruction("FREE", listOf(expr(statement.ptrExpr)), statement.pos.line))
      is Stmt.RegLoadStmt -> output.add(SdNativeInstruction("REG_LOAD", listOf(statement.regName, expr(statement.valueExpr)), statement.pos.line))
      is Stmt.RegPushNullifyStmt -> output.add(SdNativeInstruction("REG_NULLIFY", listOf(
        statement.destVarName ?: "",
        statement.destVarType ?: "",
        statement.registers.joinToString(","),
      ), statement.pos.line))
      is Stmt.InitFlagStmt -> output.add(SdNativeInstruction("DEFK", listOf(statement.symbol), statement.pos.line))
      is Stmt.AaCEnterStmt -> output.add(SdNativeInstruction("AAC_ENTER", listOf(statement.isPermanent.toString()), statement.pos.line))
      is Stmt.BlockScopeStmt -> {
        output.add(SdNativeInstruction("SCOPE_BEGIN", emptyList(), statement.pos.line))
        emitStatements(statement.body, output)
        output.add(SdNativeInstruction("SCOPE_END", emptyList(), statement.pos.line))
      }
    }
  }

  private fun statementStmt(statement: Stmt): String = when (statement) {
    is Stmt.IncDecStmt -> "${expr(statement.target)}${if (statement.isIncrement) "++" else "--"}"
    is Stmt.AssignStmt -> "${expr(statement.target)}=${expr(statement.value)}"
    else -> statement.javaClass.simpleName
  }

  private fun expr(expression: Expr): String = when (expression) {
    is Expr.IntLit -> expression.value.toString()
    is Expr.FloatLit -> expression.value.toString()
    is Expr.StrLit -> "\"${expression.value}\""
    is Expr.BoolLit -> expression.value.toString()
    is Expr.ArrayLit -> "[${expression.elements.joinToString(",") { expr(it) }}]"
    is Expr.VarExpr -> expression.name
    is Expr.GlobalVarExpr -> "global.${expression.name}"
    is Expr.RegExpr -> expression.regName
    is Expr.MemberExpr -> "${expr(expression.target)}.${expression.field}"
    is Expr.IndexExpr -> "${expr(expression.target)}[${expr(expression.index)}]"
    is Expr.AddrOfExpr -> "&${expr(expression.target)}"
    is Expr.DerefExpr -> "*${expr(expression.ptrExpr)}"
    is Expr.BorrowDerefExpr -> "*m(${expression.varName})"
    is Expr.UnaryExpr -> "${expression.op}(${expr(expression.operand)})"
    is Expr.BinaryExpr -> "(${expr(expression.left)} ${expression.op} ${expr(expression.right)})"
    is Expr.CallExpr -> "${expression.module?.let { "$it." } ?: ""}${expression.name}(${expression.args.joinToString(",") { expr(it) }})"
  }
}
