package com.example

import com.example.sdide.engine.SdMAssembler
import com.example.sdide.engine.SdMRuntimeException
import com.example.sdide.engine.SdMVirtualMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SdMVirtualMachineTest {
  @Test
  fun assemblesAndRunsTheChapter27SumLoop() {
    val assembled = SdMAssembler.assemble(
      """
        sta main
        *m
        mv r1,0
        mv r2,10
        lp:
        ad r1,r2
        ai r2,-1
        jn r2,lp
        pt r1
        hl
        :&
        ed
      """.trimIndent(),
    )

    assertNull(assembled.error)
    val program = assembled.program ?: throw AssertionError("Expected assembled SdM program")
    assertEquals(2, program.symbols["lp"])
    assertEquals(0x01100000, program.words[0])
    assertEquals(0x0120000A, program.words[1])
    assertEquals(0x03120000, program.words[2])
    assertEquals(0x0D20FFFF, program.words[3])
    val result = SdMVirtualMachine.run(program)
    assertEquals(listOf(55), result.output)
    assertEquals(34, result.steps)
    assertEquals(0, result.registers[0])
  }

  @Test
  fun resolvesForwardDataLabelsAndLoadsWordMemory() {
    val assembled = SdMAssembler.assemble(
      """
        sta main
        *m
        mv r2,mang
        ld r1,[r2+0]
        ld r3,[r2+1]
        ad r1,r3
        ld r3,[r2+2]
        ad r1,r3
        pt r1
        hl
        mang:
        dd 4,7,1
        :&
        ed
      """.trimIndent(),
    )

    assertNull(assembled.error)
    val program = assembled.program ?: throw AssertionError("Expected assembled SdM program")
    assertEquals(8, program.symbols["mang"])
    assertEquals(0x01200008, program.words[0])
    assertEquals(listOf(12), SdMVirtualMachine.run(program).output)
  }

  @Test
  fun usesRefAddressesAndWritesBackToWordMemory() {
    val assembled = SdMAssembler.assemble(
      """
        ref* tong : 0x0800 : $
        sta main
        *m
        mv r2,tong
        mv r1,3
        mv r3,4
        ad r1,r3
        st [r2+0],r1
        mv r1,0
        ld r4,[r2+0]
        pt r4
        hl
        :&
        ed
      """.trimIndent(),
    )

    assertNull(assembled.error)
    val result = SdMVirtualMachine.run(assembled.program!!)
    assertEquals(listOf(7), result.output)
    assertEquals(7, result.changedMemory[0x0800])
  }

  @Test
  fun supportsFullFormInstructionsAndRequiresTheDataTerminator() {
    val source = """
      sta main
      iid: mv r1, 5 : $
      iid: pt r1 : $
      iid: hl : $
      data:
      iid: dd 0x1234 : ₫
      ed
    """.trimIndent()
    val assembled = SdMAssembler.assemble(source)

    assertNull(assembled.error)
    assertEquals(listOf(5), SdMVirtualMachine.run(assembled.program!!).output)
    assertEquals(0x00001234, assembled.program.words.last())

    val invalidData = SdMAssembler.assemble(
      """
        sta main
        iid: hl : $
        data:
        iid: dd 1 : $
        ed
      """.trimIndent(),
    )
    assertTrue(invalidData.error.orEmpty().contains("dd phải kết thúc bằng ₫"))
  }

  @Test
  fun callsFunctionsAndUsesTheStackPointerAndLinkRegister() {
    val assembled = SdMAssembler.assemble(
      """
        sta main
        *m
        mv r1,7
        cl bp
        pt r1
        hl
        :&
        ed
        sta bp
        *m
        ps lr
        ml r1,r1
        pp lr
        rt
        :&
        ed
      """.trimIndent(),
    )

    assertNull(assembled.error)
    val result = SdMVirtualMachine.run(assembled.program!!)
    assertEquals(listOf(49), result.output)
    assertEquals(61_440, result.registers[6])
  }

  @Test
  fun implementsBitwiseOperationsConditionalBranchesAndImmutableZeroRegister() {
    val assembled = SdMAssembler.assemble(
      """
        sta main
        *m
        mv r0,7
        pt r0
        mv r1,5
        mv r2,3
        sb r1,r2
        pt r1
        or r1,r2
        pt r1
        xr r1,r2
        pt r1
        nt r1
        sl r1,1
        sr r1,31
        pt r1
        mv r1,-1
        jz r0,zero
        mv r3,99
        jm done
        zero:
        mv r3,7
        jl r1,negative
        mv r3,99
        negative:
        pt r3
        jm done
        done:
        hl
        :&
        ed
      """.trimIndent(),
    )

    assertNull(assembled.error)
    val result = SdMVirtualMachine.run(assembled.program!!)
    assertEquals(listOf(0, 2, 3, 0, 1, 7), result.output)
    assertEquals(0, result.registers[0])
  }

  @Test
  fun reportsInvalidLabelsAndRuntimeFaultsInsteadOfReturningSuccess() {
    val missingLabel = SdMAssembler.assemble(
      """
        sta main
        *m
        jm nowhere
        :&
        ed
      """.trimIndent(),
    )
    assertNull(missingLabel.program)
    assertNotNull(missingLabel.error)

    val divideByZero = SdMAssembler.assemble(
      """
        sta main
        *m
        mv r1,5
        mv r2,0
        dv r1,r2
        hl
        :&
        ed
      """.trimIndent(),
    )
    assertNull(divideByZero.error)
    assertFalse(divideByZero.program == null)
    try {
      SdMVirtualMachine.run(divideByZero.program!!)
      throw AssertionError("Expected division by zero to stop the machine")
    } catch (e: SdMRuntimeException) {
      assertTrue(e.message.orEmpty().contains("Chia cho 0"))
    }
  }
}
