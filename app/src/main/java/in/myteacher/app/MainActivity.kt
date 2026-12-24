package `in`.myteacher.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.sceneview.SceneView
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.node.ModelNode
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private val teacherActions = listOf(
    "Idle", "Walk", "Talk with gestures", "Write on the board",
    "Point at the board", "Wave", "Laugh", "Cry", "Clap", "Point",
    "Sit down (chair)", "Sit idle (chair)", "Stand up (chair)",
    "Turn left 90°", "Turn right 90°", "Full turn 360°"
)

private val faceExpressions = listOf(
    "Neutral", "Tired", "Bored", "Confused", "Smirk", "Happy",
    "Laugh", "Sad", "Crying", "Pain", "Angry", "Contempt",
    "Disgusted", "Surprised", "Fear", "Scream"
)

// GLB morph-target order, read directly from The_Gentleman.glb.
private fun expressionWeights(expression: String): FloatArray {
    val w = FloatArray(34)
    when (expression) {
        "Tired" -> { w[4] = .45f; w[5] = .45f; w[6] = .25f; w[7] = .25f }
        "Bored" -> { w[4] = .35f; w[5] = .35f; w[15] = .25f }
        "Confused" -> { w[8] = .55f; w[6] = .25f; w[11] = .12f }
        "Smirk" -> { w[12] = .65f; w[14] = .18f }
        "Happy" -> { w[12] = .85f; w[4] = .18f; w[5] = .18f }
        "Laugh" -> { w[12] = .9f; w[11] = .55f; w[4] = .5f; w[5] = .5f }
        "Sad" -> { w[13] = .8f; w[8] = .55f }
        "Crying" -> { w[13] = .9f; w[8] = .75f; w[4] = .35f; w[5] = .35f }
        "Pain" -> { w[15] = .7f; w[4] = .65f; w[5] = .65f; w[6] = .5f; w[7] = .5f }
        "Angry" -> { w[6] = .8f; w[7] = .8f; w[15] = .55f; w[4] = .25f; w[5] = .25f }
        "Contempt" -> { w[12] = .25f; w[17] = .6f }
        "Disgusted" -> { w[13] = .4f; w[17] = .75f; w[18] = .75f }
        "Surprised" -> { w[2] = .8f; w[3] = .8f; w[8] = .55f; w[11] = .65f }
        "Fear" -> { w[2] = .8f; w[3] = .8f; w[8] = .65f; w[16] = .45f }
        "Scream" -> { w[2] = .6f; w[3] = .6f; w[11] = 1f; w[16] = .7f }
    }
    return w
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { TeacherStudio() } }
    }
}

@Composable
private fun TeacherModelPreview(
    selectedAction: String,
    selectedExpression: String
) {
    val modelNode = remember { mutableStateOf<ModelNode?>(null) }
    Box(
        Modifier.fillMaxWidth().height(224.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF20252B)),
        contentAlignment = Alignment.Center
    ) {
        SceneView(modifier = Modifier.fillMaxSize()) {
            val teacher = rememberModelInstance(modelLoader, "models/The_Gentleman.glb")
            if (teacher != null) {
                ModelNode(
                    modelInstance = teacher,
                    scaleToUnits = 1.0f,
                    autoAnimate = false,
                    apply = { modelNode.value = this }
                )
            } else {
                Text("Loading 3D teacher…", color = Color.White)
            }
        }
    }

    LaunchedEffect(modelNode.value, selectedAction) {
        modelNode.value?.let { node ->
            node.playingAnimations.clear()
            val loops = selectedAction in setOf(
                "Idle", "Walk", "Talk with gestures", "Write on the board",
                "Point at the board", "Sit idle (chair)"
            )
            node.playAnimation(selectedAction, loop = loops)
        }
    }

    LaunchedEffect(modelNode.value, selectedExpression) {
        val node = modelNode.value ?: return@LaunchedEffect
        node.setMorphWeights(expressionWeights(selectedExpression), 0)
    }

    // Natural blinking uses the model's real left/right eyelid morph targets.
    LaunchedEffect(modelNode.value, selectedExpression) {
        val node = modelNode.value ?: return@LaunchedEffect
        val base = expressionWeights(selectedExpression)
        while (isActive) {
            delay(2600)
            val blink = base.copyOf()
            blink[0] = 1f
            blink[1] = 1f
            node.setMorphWeights(blink, 0)
            delay(130)
            node.setMorphWeights(base, 0)
        }
    }
}

@Composable
private fun TeacherStudio() {
    val context = LocalContext.current
    val pages = remember { mutableStateListOf<Uri>() }
    var selectedPage by remember { mutableIntStateOf(0) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var selectedAction by remember { mutableStateOf("Idle") }
    var selectedExpression by remember { mutableStateOf("Neutral") }

    val importPages = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { picked ->
        picked.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            if (!pages.contains(uri)) pages.add(uri)
        }
        if (pages.isNotEmpty()) selectedPage = pages.lastIndex
        scale = 1f
        offsetX = 0f
        offsetY = 0f
    }

    Surface(Modifier.fillMaxSize(), color = Color(0xFFF3F4F6)) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("MY TEACHER", style = MaterialTheme.typography.titleLarge)
                    Text("Lesson studio", style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = { importPages.launch(arrayOf("image/*")) }) {
                    Text("Add pages")
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("3D TEACHER", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            TeacherModelPreview(selectedAction, selectedExpression)

            Text("BODY ACTION", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(teacherActions) { _, action ->
                    FilterChip(
                        selected = selectedAction == action,
                        onClick = { selectedAction = action },
                        label = { Text(action) }
                    )
                }
            }
            Text("FACE EXPRESSION", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(faceExpressions) { _, expression ->
                    FilterChip(
                        selected = selectedExpression == expression,
                        onClick = { selectedExpression = expression },
                        label = { Text(expression) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("LESSON BOARD", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF20252B)),
                contentAlignment = Alignment.Center
            ) {
                if (pages.isEmpty()) {
                    Text(
                        "Add lesson photos to show them on the board.",
                        color = Color.White,
                        modifier = Modifier.padding(24.dp)
                    )
                } else {
                    AsyncImage(
                        model = pages[selectedPage],
                        contentDescription = "Lesson page ${selectedPage + 1}",
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }.pointerInput(selectedPage) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(0.5f, 5f)
                                offsetX += pan.x
                                offsetY += pan.y
                            }
                        },
                        contentScale = ContentScale.Fit
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Pages: ${pages.size}")
                Text(if (pages.isEmpty()) "No page selected" else "Page ${selectedPage + 1}")
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(pages) { index, uri ->
                    Card(
                        onClick = {
                            selectedPage = index
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        },
                        modifier = Modifier.size(width = 92.dp, height = 74.dp)
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            AsyncImage(
                                uri,
                                "Page ${index + 1}",
                                Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                "${index + 1}",
                                Modifier.align(Alignment.BottomEnd)
                                    .background(Color.Black.copy(alpha = 0.7f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
