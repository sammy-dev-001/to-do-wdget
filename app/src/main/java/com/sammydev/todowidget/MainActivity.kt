package com.sammydev.todowidget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sammydev.todowidget.ui.theme.DesignTokens

const val EXTRA_FROM_MANAGER = "from_manager"

/**
 * Onboarding / help activity — explains how to place the widgets on the home screen
 * and routes to Tasks or Notes in [TaskManagerActivity].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val fromManager = intent.getBooleanExtra(EXTRA_FROM_MANAGER, false)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF0D0D0F),
                    surface = Color(0xFF1C1C1E),
                    primary = Color(0xFF0A84FF),
                    onPrimary = Color.White,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                OnboardingScreen(fromManager = fromManager)
            }
        }
    }
}

private fun navigateToManager(context: android.content.Context, fromManager: Boolean, openTab: String? = null) {
    if (!fromManager || openTab != null) {
        val intent = Intent(context, TaskManagerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (openTab != null) putExtra("open_tab", openTab)
        }
        context.startActivity(intent)
    }
    (context as? Activity)?.finish()
}

@Composable
private fun OnboardingScreen(fromManager: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(DesignTokens.SheetGradientColors))
    ) {
        val context = LocalContext.current

        // Top Right Dismiss Button
        IconButton(
            onClick = { navigateToManager(context, fromManager) },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .padding(top = 24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close",
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // App icon
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(DesignTokens.PrimaryActionGradient)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "WidgIt",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Your tasks and notes, always on your home screen.",
                fontSize = 16.sp,
                color = Color(0xFF8E8E93),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(48.dp))

            // Step-by-step instructions card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1C1E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = "How to add the widget",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                    StepRow(step = "1", text = "Long-press an empty area on your home screen")
                    StepRow(step = "2", text = "Tap \"Widgets\"")
                    StepRow(step = "3", text = "Find \"WidgIt\" and drag a Tasks or Notes widget to your home screen")
                    StepRow(step = "4", text = "Tap \"+\" on the widget to add tasks or pin a note")
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { navigateToManager(context, fromManager, openTab = "TASKS") },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .background(Brush.linearGradient(DesignTokens.PrimaryActionGradient), RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                ) {
                    Text(
                        text = "Tasks",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Button(
                    onClick = { navigateToManager(context, fromManager, openTab = "NOTES") },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .background(Brush.linearGradient(DesignTokens.CardSurfaceGradient), RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                ) {
                    Text(
                        text = "Notes",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun StepRow(step: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(DesignTokens.PrimaryActionGradient)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = step, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            color = Color(0xFFAEAEB2),
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
