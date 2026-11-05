package com.signswipe.korean.ui.sheets

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.korean.BuildConfig
import com.signswipe.korean.R
import com.signswipe.korean.di.AppContainer
import com.signswipe.korean.ui.components.PrimaryButton
import com.signswipe.korean.ui.theme.Palette

private val REASONS = listOf(R.string.reason_translation, R.string.reason_image, R.string.reason_privacy, R.string.reason_copyright, R.string.reason_other)

/** Wraps the app and offers a report sheet for any card (FR-RP-01). No server: the device's mail app sends it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheetHost(c: AppContainer, content: @Composable (openReport: (String) -> Unit) -> Unit) {
    var cardId by remember { mutableStateOf<String?>(null) }
    content { cardId = it }
    val id = cardId ?: return
    var reason by remember(id) { mutableStateOf<Int?>(null) }
    var copied by remember(id) { mutableStateOf(false) }
    val ctx = LocalContext.current
    // opens fully so "Send report" is never hidden behind the navigation bar (QA Q12)
    ModalBottomSheet(onDismissRequest = { cardId = null }, containerColor = Palette.bg, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(stringResource(R.string.report_title), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
            Spacer(Modifier.height(12.dp))
            REASONS.forEach { r ->
                val sel = reason == r
                Text(
                    stringResource(r), fontWeight = FontWeight.SemiBold, color = Palette.ink,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        .background(Palette.surface, RoundedCornerShape(14.dp))
                        .border(if (sel) 2.dp else 0.dp, if (sel) Palette.accentText else Color.Transparent, RoundedCornerShape(14.dp))
                        .clickable { reason = r }.padding(16.dp),
                )
            }
            if (copied) Text(stringResource(R.string.report_copied), color = Palette.ink2, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
            val reasonText = reason?.let { stringResource(it) }
            PrimaryButton(stringResource(R.string.send_report), enabled = reason != null) {
                val body = "card: $id\napp: ${BuildConfig.VERSION_NAME}\ncontent: 1\nreason: $reasonText"
                if (sendMail(ctx, body)) cardId = null else { copy(ctx, body); copied = true }
            }
        }
    }
}

private fun sendMail(ctx: Context, body: String): Boolean {
    val to = BuildConfig.REPORT_EMAIL // undecided (FR-RP-01); an empty address still opens a draft
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$to")).apply {
        putExtra(Intent.EXTRA_SUBJECT, "SignSwipe report")
        putExtra(Intent.EXTRA_TEXT, body)
    }
    return try { ctx.startActivity(intent); true } catch (_: ActivityNotFoundException) { false }
}

private fun copy(ctx: Context, body: String) {
    ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("report", body))
}
