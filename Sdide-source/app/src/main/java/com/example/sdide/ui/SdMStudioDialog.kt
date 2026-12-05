package com.example.sdide.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.sdide.engine.SdMAssembler
import com.example.sdide.engine.SdMRuntimeException
import com.example.sdide.engine.SdMVirtualMachine
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

private val sdmLoopSample = """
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
""".trimIndent()

@Composable
fun SdMStudioDialog(onDismiss: () -> Unit) {
  var source by remember { mutableStateOf(sdmLoopSample) }
  var output by remember { mutableStateOf("Chạy ví dụ để xem kết quả.") }
  var hasError by remember { mutableStateOf(false) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.96f)
        .fillMaxHeight(0.92f),
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Máy SdM • v11", style = MaterialTheme.typography.titleMedium)
            Text(
              "Trình hợp dịch và mô phỏng ISA 32-bit ở Chương 24–30",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Đóng SdM Studio")
          }
        }

        Text(
          "8 thanh ghi r0–r7 • 65.536 ô nhớ 32-bit • mã máy không chạy trên CPU điện thoại",
          style = MaterialTheme.typography.bodySmall,
        )

        OutlinedTextField(
          value = source,
          onValueChange = { source = it },
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          label = { Text("Chương trình SdM") },
          textStyle = MaterialTheme.typography.bodySmall.copy(
            fontFamily = JetBrainsMonoFamily,
            fontSize = 12.sp,
          ),
          maxLines = 30,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = { source = sdmLoopSample },
            modifier = Modifier.weight(1f),
          ) {
            Text("Nạp ví dụ tổng 1..10")
          }
          Button(
            modifier = Modifier.weight(1f),
            onClick = {
              val assembly = SdMAssembler.assemble(source)
              val program = assembly.program
              if (program == null) {
                output = assembly.error ?: "Không hợp dịch được chương trình SdM."
                hasError = true
              } else {
                try {
                  val result = SdMVirtualMachine.run(program)
                  val machineWords = program.words.mapIndexed { address, word ->
                    "$address  0x${String.format(Locale.ROOT, "%08X", word)}"
                  }.joinToString("\n")
                  val symbols = program.symbols.entries
                    .sortedBy { it.value }
                    .joinToString(", ") { "${it.key}=${it.value}" }
                  output = buildString {
                    appendLine("Kết quả pt: ${result.output.joinToString(", ").ifEmpty { "(không có)" }}")
                    appendLine("Số lệnh: ${result.steps} • PC: ${result.pc}")
                    appendLine("Thanh ghi: ${result.registers.mapIndexed { i, value -> "r$i=$value" }.joinToString("  ")}")
                    if (symbols.isNotBlank()) appendLine("Nhãn: $symbols")
                    appendLine()
                    append("Mã máy:\n$machineWords")
                  }
                  hasError = false
                } catch (e: SdMRuntimeException) {
                  output = e.message ?: "Máy SdM dừng do lỗi khi chạy."
                  hasError = true
                }
              }
            },
          ) {
            Text("Hợp dịch & chạy")
          }
        }

        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
          color = MaterialTheme.colorScheme.background,
          shape = RoundedCornerShape(10.dp),
        ) {
          SelectionContainer {
            Text(
              text = output,
              modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
              fontFamily = JetBrainsMonoFamily,
              fontSize = 11.sp,
              lineHeight = 16.sp,
              fontWeight = if (hasError) FontWeight.Medium else FontWeight.Normal,
              color = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
        Spacer(Modifier.height(2.dp))
      }
    }
  }
}
