package com.tulia.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.tulia.app.R
import com.tulia.app.core.OemProtectionGuide
import com.tulia.app.core.PermissionHelper

@Composable
fun OnboardingScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val oemGuide = remember { OemProtectionGuide.getGuide() }

    var overlayGranted by remember { mutableStateOf(PermissionHelper.canDrawOverlays(context)) }
    var accessibilityGranted by remember { mutableStateOf(PermissionHelper.isAccessibilityEnabled(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = PermissionHelper.canDrawOverlays(context)
                accessibilityGranted = PermissionHelper.isAccessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val ready = overlayGranted && accessibilityGranted

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = stringResource(R.string.onboarding_title),
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
        )

        Text(
            text = stringResource(
                if (ready) R.string.status_ready else R.string.status_missing_permissions,
            ),
            color = if (ready) Color(0xFF7DDA92) else Color(0xFFE8B86D),
            style = MaterialTheme.typography.bodyLarge,
        )

        PermissionCard(
            title = stringResource(R.string.overlay_permission_title),
            body = stringResource(R.string.overlay_permission_body),
            granted = overlayGranted,
            onGrant = { context.startActivity(PermissionHelper.overlaySettingsIntent(context)) },
        )

        PermissionCard(
            title = stringResource(R.string.accessibility_permission_title),
            body = stringResource(R.string.accessibility_permission_body),
            granted = accessibilityGranted,
            onGrant = { context.startActivity(PermissionHelper.accessibilitySettingsIntent()) },
        )

        OemGuideSection(guide = oemGuide)
    }
}

@Composable
fun OemGuideSection(guide: OemProtectionGuide.Guide) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.oem_guide_title, guide.brandDisplayName),
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = guide.summary,
            color = Color(0xFFB0B0B0),
            style = MaterialTheme.typography.bodyMedium,
        )
        guide.steps.forEachIndexed { index, step ->
            Text(
                text = "${index + 1}. $step",
                color = Color(0xFFD0D0D0),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        guide.extraTips.forEach { tip ->
            Text(
                text = "• $tip",
                color = Color(0xFF909090),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    body: String,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = title, color = Color.White, fontWeight = FontWeight.SemiBold)
        Text(text = body, color = Color(0xFFB0B0B0), style = MaterialTheme.typography.bodyMedium)
        if (!granted) {
            Button(
                onClick = onGrant,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black,
                ),
            ) {
                Text(stringResource(R.string.grant_permission))
            }
        } else {
            Text(text = "Enabled", color = Color(0xFF7DDA92))
        }
    }
}
