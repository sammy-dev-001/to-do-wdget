package com.sammydev.todowidget

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.sammydev.todowidget.data.TodoConstraints
import com.sammydev.todowidget.data.TodoWidgetRepository
import com.sammydev.todowidget.widget.TodoAppWidget
import com.sammydev.todowidget.widget.TodoWidgetReceiver
import kotlinx.coroutines.launch

class AddTaskActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            var taskText by remember { mutableStateOf("") }
            val focusRequester = remember { FocusRequester() }
            val charCount = taskText.length
            val isOverLimit = charCount > TodoConstraints.MAX_TEXT_LENGTH

            // Auto-focus the field when the activity opens
            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1C1E)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "New Task",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        Text(
                            text = "Up to ${TodoConstraints.MAX_TEXT_LENGTH} characters",
                            color = Color(0xFF8E8E93),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )

                        OutlinedTextField(
                            value = taskText,
                            onValueChange = { if (it.length <= TodoConstraints.MAX_TEXT_LENGTH + 10) taskText = it },
                            placeholder = { Text("What needs to be done?", color = Color(0xFF636366)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = if (isOverLimit) Color(0xFFFF453A) else Color(0xFF0A84FF),
                                unfocusedBorderColor = Color(0xFF3A3A3C),
                                cursorColor = Color(0xFF0A84FF)
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = { if (!isOverLimit) saveTaskAndFinish(taskText) }
                            ),
                            singleLine = true,
                            isError = isOverLimit,
                            supportingText = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Text(
                                        text = "$charCount / ${TodoConstraints.MAX_TEXT_LENGTH}",
                                        color = if (isOverLimit) Color(0xFFFF453A) else Color(0xFF8E8E93),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { finish() }) {
                                Text("Cancel", color = Color(0xFF8E8E93))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { saveTaskAndFinish(taskText) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0A84FF),
                                    disabledContainerColor = Color(0xFF2C2C2E)
                                ),
                                enabled = taskText.isNotBlank() && !isOverLimit
                            ) {
                                Text("Save", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun saveTaskAndFinish(text: String) {
        if (text.isBlank()) return

        lifecycleScope.launch {
            val context = applicationContext
            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(TodoAppWidget::class.java)
            val repository = TodoWidgetRepository(context)
            var atCapacity = false

            glanceIds.forEach { glanceId ->
                val added = repository.addTask(glanceId, text.trim())
                if (!added) atCapacity = true
                TodoAppWidget().update(context, glanceId)
            }

            if (atCapacity) {
                Toast.makeText(
                    context,
                    "Widget is full (max ${TodoConstraints.MAX_TASKS} tasks). " +
                        "Clear some tasks first.",
                    Toast.LENGTH_LONG
                ).show()
            }

            finish()
        }
    }
}
