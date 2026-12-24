package io.github.artcraftandroid.capcraft.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.artcraftandroid.capcraft.ui.Palette
import io.github.artcraftandroid.capcraft.ui.Type
import kotlinx.coroutines.delay

/** A structured action drawer with architectural corners and hairline dividers. */
@Composable
fun ActionSheet(
    title: String? = null,
    body: String? = null,
    actions: List<Pair<String, () -> Unit>>,
    destructive: Set<String> = emptySet(),
    onDismiss: () -> Unit,
) {
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    BackHandler(onBack = onDismiss)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xB8000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visibleState = shown,
            enter = slideInVertically(tween(200)) { it },
            exit = slideOutVertically(tween(150)) { it },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .navigationBarsPadding()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Palette.Panel)
                    .border(1.dp, Palette.Divider, RoundedCornerShape(12.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Accent))
                if (title != null || body != null) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                        title?.let { Text(it, style = Type.BodyStrong, maxLines = 1) }
                        body?.let {
                            Spacer(Modifier.height(4.dp))
                            Text(it, style = Type.Small)
                        }
                    }
                    Divider()
                }
                for ((label, action) in actions) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onDismiss(); action() }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Text(label, style = Type.Body.copy(color = if (label in destructive) Palette.Danger else Palette.Text))
                    }
                    Divider()
                }
                Box(
                    Modifier.fillMaxWidth().background(Palette.Chrome).clickable(onClick = onDismiss).padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Cancel", style = Type.BodyStrong.copy(color = Palette.TextSecondary)) }
            }
        }
    }
}

@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(0.75.dp).background(Palette.Divider))
}

/** A crisp studio confirmation dialog. */
@Composable
fun ConfirmDialog(
    text: String,
    confirm: String,
    destructive: Boolean = false,
    onDismiss: () -> Unit,
    content: (@Composable () -> Unit)? = null,
    onConfirm: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Palette.Panel)
                .border(1.dp, Palette.Rim, RoundedCornerShape(10.dp)),
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(if (destructive) Palette.Danger else Palette.Accent))
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp)) {
                Text(text, style = Type.BodyStrong.copy(textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
                content?.let {
                    Spacer(Modifier.height(14.dp))
                    it()
                }
            }
            Divider()
            Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Box(Modifier.weight(1f).fillMaxSize().clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                    Text("Cancel", style = Type.Body.copy(color = Palette.TextSecondary))
                }
                Box(Modifier.height(48.dp).background(Palette.Divider).padding(end = 0.75.dp))
                Box(Modifier.weight(1f).fillMaxSize().clickable(onClick = onConfirm), contentAlignment = Alignment.Center) {
                    Text(confirm, style = Type.BodyStrong.copy(color = if (destructive) Palette.Danger else Palette.Accent))
                }
            }
        }
    }
}

/** A crisp status notice pill-free bar that fades automatically. */
@Composable
fun Toast(message: String?, bottom: androidx.compose.ui.unit.Dp = 120.dp, onGone: () -> Unit) {
    if (message == null) return
    LaunchedEffect(message) {
        delay(2200)
        onGone()
    }
    Box(Modifier.fillMaxSize().padding(bottom = bottom), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible = true, enter = fadeIn(tween(120)), exit = fadeOut(tween(180))) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Palette.Chrome.copy(alpha = 0.96f))
                    .border(1.dp, Palette.Rim, RoundedCornerShape(6.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .padding(end = 8.dp)
                        .height(12.dp)
                        .background(Palette.Accent)
                        .padding(end = 2.5.dp),
                )
                Text(message, style = Type.Small.copy(color = Palette.Text))
            }
        }
    }
}
