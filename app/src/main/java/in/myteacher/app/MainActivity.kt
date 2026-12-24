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
import androidx.compose.foundation.lazy.items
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
import io.github.sceneview.math.Rotation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

// Exactly the requested 21-point character control list.
private val characterPoints = listOf(
    "Full body", "Face Rig", "Eye movement", "Natural blinking",
    "Eyebrow movement", "Mouth movement", "Jaw movement", "Neck movement",
    "Shoulder movement", "Arm movement", "Elbow movement", "Wrist movement",
    "Finger movement", "Hand gestures", "Leg movement", "Walking",
    "Turning", "Standing", "Sitting", "Walk to board", "Turn back"
)

private val bodyLanguageActions = listOf(
    "दोनों हाथों से समझाना",
    "एक हाथ से इशारा",
    "उँगली से शब्द दिखाना",
    "बोर्ड की तरफ देखना",
    "विद्यार्थी की तरफ देखना",
    "Camera की तरफ देखना",
    "हाथ से गिनती करना",
    "हथेली खोलकर समझाना",
    "सिर हिलाना",
    "सहमति दिखाना",
    "सवाल पूछते समय रुकना",
    "जवाब सुनने वाला भाव",
    "बोर्ड पर लिखने का अभिनय",
    "फोटो के हिस्से की तरफ इशारा",
    "चलते हुए समझाना",
    "बोलते समय प्राकृतिक शरीर की गति"
)

private fun animationForBodyLanguage(action: String): String = when (action) {
    "दोनों हाथों से समझाना", "हथेली खोलकर समझाना" -> "Talk with gestures"
    "एक हाथ से इशारा" -> "Point"
    "उँगली से शब्द दिखाना", "फोटो के हिस्से की तरफ इशारा" -> "Point at the board"
    "बोर्ड की तरफ देखना", "विद्यार्थी की तरफ देखना", "Camera की तरफ देखना" -> "Look around"
    "हाथ से गिनती करना" -> "Coach: clap and point"
    "सिर हिलाना" -> "Talk"
    "सहमति दिखाना" -> "Thumbs up"
    "सवाल पूछते समय रुकना", "जवाब सुनने वाला भाव" -> "Idle"
    "बोर्ड पर लिखने का अभिनय" -> "Write on the board"
    "चलते हुए समझाना" -> "Walk"
    "बोलते समय प्राकृतिक शरीर की गति" -> "Talk with gestures"
    else -> "Idle"
}

private val faceExpressions = listOf(
    "Neutral", "Tired", "Bored", "Shy", "Confused", "Smirk", "Flirty",
    "Happy", "Laugh", "Sad", "Crying", "Pain", "Angry", "Contempt",
    "Disgusted", "Surprised", "Fear", "Scream",
    "Normal", "Serious", "Thinking", "Smiling", "Explaining", "Motivating"
)

// Target order verified from the original GLB mesh.extras.targetNames.
private fun expressionWeights(expression: String): FloatArray {
    val w = FloatArray(34)
    when (expression) {
        "Normal", "Neutral" -> { /* relaxed base face */ }
        "Serious" -> { w[6] = .35f; w[7] = .35f; w[15] = .12f }
        "Thinking" -> { w[8] = .45f; w[9] = .2f; w[10] = .2f; w[4] = .12f; w[5] = .12f }
        "Smiling" -> { w[12] = .75f; w[4] = .1f; w[5] = .1f }
        "Explaining" -> { w[12] = .28f; w[11] = .25f; w[29] = .18f }
        "Motivating" -> { w[12] = .65f; w[8] = .3f; w[9] = .2f; w[10] = .2f }
        "Tired" -> { w[4] = .4f; w[5] = .4f; w[6] = .2f; w[7] = .2f }
        "Bored" -> { w[4] = .3f; w[5] = .3f; w[15] = .25f }
        "Shy" -> { w[4] = .25f; w[5] = .25f; w[12] = .25f; w[14] = .25f }
        "Confused" -> { w[8] = .65f; w[9] = .25f; w[11] = .12f }
        "Smirk" -> { w[12] = .65f; w[10] = .15f }
        "Flirty" -> { w[12] = .45f; w[4] = .2f; w[5] = .2f; w[14] = .2f }
        "Happy" -> { w[12] = .85f; w[4] = .15f; w[5] = .15f }
        "Laugh" -> { w[12] = .9f; w[11] = .55f; w[4] = .45f; w[5] = .45f }
        "Sad" -> { w[13] = .8f; w[8] = .45f }
        "Crying" -> { w[13] = .9f; w[8] = .65f; w[4] = .25f; w[5] = .25f }
        "Pain" -> { w[15] = .7f; w[6] = .5f; w[7] = .5f; w[4] = .4f; w[5] = .4f }
        "Angry" -> { w[6] = .8f; w[7] = .8f; w[15] = .5f }
        "Contempt" -> { w[12] = .2f; w[17] = .55f }
        "Disgusted" -> { w[17] = .75f; w[18] = .75f; w[13] = .3f }
        "Surprised" -> { w[2] = .8f; w[3] = .8f; w[8] = .55f; w[11] = .65f }
        "Fear" -> { w[2] = .8f; w[3] = .8f; w[8] = .65f; w[16] = .4f }
        "Scream" -> { w[2] = .6f; w[3] = .6f; w[11] = 1f; w[16] = .7f }
    }
    return w
}

private data class JointMotion(val joint: String, val axis: Int, val amplitude: Float, val speed: Float = 1f)

private fun jointMotions(point: String, action: String?): List<JointMotion> {
    if (action != null) return when (action) {
        "दोनों हाथों से समझाना" -> listOf(JointMotion("LeftArm",2,13f),JointMotion("RightArm",2,-13f),JointMotion("LeftForeArm",2,10f),JointMotion("RightForeArm",2,-10f))
        "एक हाथ से इशारा" -> listOf(JointMotion("RightArm",2,-24f),JointMotion("RightForeArm",2,-18f))
        "उँगली से शब्द दिखाना", "फोटो के हिस्से की तरफ इशारा" -> listOf(JointMotion("RightArm",2,-18f),JointMotion("RightForeArm",2,-12f),JointMotion("RightHandIndex1",2,-16f),JointMotion("RightHandIndex2",2,-12f))
        "बोर्ड की तरफ देखना" -> listOf(JointMotion("Neck",1,12f))
        "विद्यार्थी की तरफ देखना", "Camera की तरफ देखना" -> listOf(JointMotion("Head",1,8f),JointMotion("LeftEye",1,8f),JointMotion("RightEye",1,8f))
        "हाथ से गिनती करना" -> listOf(JointMotion("RightArm",2,-12f),JointMotion("RightHandIndex1",2,-12f),JointMotion("RightHandMiddle1",2,-12f),JointMotion("RightHandRing1",2,-12f))
        "हथेली खोलकर समझाना" -> listOf(JointMotion("RightArm",2,-15f),JointMotion("RightForeArm",2,-10f),JointMotion("RightHand",2,10f))
        "सिर हिलाना" -> listOf(JointMotion("Head",0,5f,1.6f))
        "सहमति दिखाना" -> listOf(JointMotion("RightArm",2,-10f),JointMotion("RightHandThumb1",2,-18f))
        "सवाल पूछते समय रुकना", "जवाब सुनने वाला भाव" -> listOf(JointMotion("Head",0,2.5f,.5f))
        "बोर्ड पर लिखने का अभिनय" -> listOf(JointMotion("RightArm",2,-20f),JointMotion("RightForeArm",2,-25f),JointMotion("RightHand",2,8f))
        "चलते हुए समझाना" -> listOf(JointMotion("LeftArm",2,8f),JointMotion("RightArm",2,-8f),JointMotion("LeftUpLeg",0,12f),JointMotion("RightUpLeg",0,-12f))
        "बोलते समय प्राकृतिक शरीर की गति" -> listOf(JointMotion("Spine2",0,1.8f),JointMotion("Head",0,1.5f),JointMotion("LeftArm",2,3f),JointMotion("RightArm",2,-3f))
        else -> emptyList()
    }
    return when(point) {
        "Shoulder movement" -> listOf(JointMotion("RightShoulder",2,9f))
        "Arm movement" -> listOf(JointMotion("RightArm",2,16f))
        "Elbow movement" -> listOf(JointMotion("RightForeArm",2,22f))
        "Wrist movement" -> listOf(JointMotion("RightHand",2,12f))
        "Finger movement" -> listOf(JointMotion("RightHandIndex1",2,18f),JointMotion("RightHandIndex2",2,14f),JointMotion("RightHandMiddle1",2,14f))
        "Hand gestures" -> listOf(JointMotion("RightHand",2,9f),JointMotion("RightHandThumb1",2,10f),JointMotion("RightHandIndex1",2,12f))
        "Neck movement" -> listOf(JointMotion("Neck",0,8f))
        "Eye movement" -> listOf(JointMotion("LeftEye",1,10f),JointMotion("RightEye",1,10f))
        "Leg movement" -> listOf(JointMotion("RightUpLeg",0,14f),JointMotion("RightLeg",0,8f))
        "Turning" -> listOf(JointMotion("Hips",1,18f),JointMotion("Spine",1,8f))
        else -> emptyList()
    }
}

private fun animationForPoint(point: String): String = when (point) {
    "Full body", "Standing" -> "Idle"
    "Face Rig", "Mouth movement", "Jaw movement" -> "Talk"
    "Eye movement", "Neck movement" -> "Look around"
    "Natural blinking", "Eyebrow movement" -> "Idle"
    "Shoulder movement", "Elbow movement" -> "Talk with gestures"
    "Arm movement" -> "Wave"
    "Wrist movement" -> "Idle" // Dedicated wrist joint driver runs below.
    "Finger movement" -> "Thumbs up"
    "Hand gestures" -> "Point at the board"
    "Leg movement", "Walking" -> "Walk"
    "Turning" -> "Turn left 90°"
    "Sitting" -> "Sit idle (chair)"
    else -> "Idle"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { TeacherStudio() } }
    }
}

@Composable
private fun TeacherModelPreview(
    selectedPoint: String,
    selectedExpression: String,
    selectedBodyLanguage: String?
) {
    val modelNode = remember { mutableStateOf<ModelNode?>(null) }

    Box(
        Modifier.fillMaxWidth().height(260.dp)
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

    LaunchedEffect(modelNode.value, selectedPoint, selectedBodyLanguage) {
        val node = modelNode.value ?: return@LaunchedEffect
        val joints = jointMotions(selectedPoint, selectedBodyLanguage).mapNotNull { motion ->
            node.emptyNodes.firstOrNull { it.name == motion.joint }?.let { motion to it }
        }
        val rest = joints.associate { (_, joint) -> joint.name to joint.rotation }
        var phase = 0f
        while (isActive) {
            joints.forEach { (motion, joint) ->
                val base = rest[joint.name] ?: return@forEach
                val delta = kotlin.math.sin(phase * motion.speed) * motion.amplitude
                joint.rotation = Rotation(
                    base.x + if (motion.axis == 0) delta else 0f,
                    base.y + if (motion.axis == 1) delta else 0f,
                    base.z + if (motion.axis == 2) delta else 0f
                )
            }
            phase += .075f
            delay(32)
        }
        joints.forEach { (_, joint) -> rest[joint.name]?.let { joint.rotation = it } }
    }

    LaunchedEffect(modelNode.value, selectedPoint) {
        val node = modelNode.value ?: return@LaunchedEffect
        when (selectedPoint) {
            "Walking" -> node.playAnimation("Walk", loop = true)
            "Standing", "Full body" -> node.playAnimation("Idle", loop = true)
            "Sitting" -> node.playAnimation("Sit idle (chair)", loop = true)
            "Walk to board" -> {
                node.playAnimation("Walk", loop = false)
                delay(2200)
                node.playingAnimations.clear()
                node.playAnimation("Write on the board", loop = true)
            }
            "Turn back" -> node.playAnimation("Turn right 90°", loop = false)
        }
    }

    // One facial driver owns all morph writes. This prevents blinking, expressions and
    // mouth motion from overwriting one another in separate concurrent coroutines.
    LaunchedEffect(modelNode.value, selectedExpression, selectedPoint) {
        val node = modelNode.value ?: return@LaunchedEffect
        val base = expressionWeights(selectedExpression)
        val talking = selectedPoint == "Mouth movement" ||
            selectedPoint == "Jaw movement" || selectedPoint == "Face Rig"
        val visemes = listOf(29, 30, 32, 33, 31, 20)
        var visemeIndex = 0
        var lastBlink = 0L
        val startedAt = System.currentTimeMillis()
        while (isActive) {
            val now = System.currentTimeMillis()
            val frame = base.copyOf()
            if (talking) {
                frame[11] = 0.32f
                frame[visemes[visemeIndex]] = 0.62f
                visemeIndex = (visemeIndex + 1) % visemes.size
            }
            if (selectedPoint == "Eyebrow movement") {
                val brow = (kotlin.math.sin((now - startedAt) / 360.0) * 0.22f + 0.28f)
                frame[8] = brow
                frame[9] = brow * 0.75f
                frame[10] = brow * 0.75f
            }
            if (selectedPoint == "Natural blinking" && now - lastBlink >= 2800L) {
                frame[0] = 1f
                frame[1] = 1f
                lastBlink = now
            }
            node.setMorphWeights(frame, 0)
            delay(if (talking) 150L else 80L)
            if (selectedPoint == "Natural blinking" && now - lastBlink < 140L) {
                node.setMorphWeights(base, 0)
            }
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
    var selectedPoint by remember { mutableStateOf("Full body") }
    var selectedExpression by remember { mutableStateOf("Neutral") }
    var selectedBodyLanguage by remember { mutableStateOf<String?>(null) }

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
            Text("3D TEACHER — 21 POINT SYSTEM", style = MaterialTheme.typography.labelLarge)
            TeacherModelPreview(selectedPoint, selectedExpression, selectedBodyLanguage)

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(characterPoints) { point ->
                    FilterChip(
                        selected = selectedPoint == point,
                        onClick = { selectedPoint = point; selectedBodyLanguage = null },
                        label = { Text(point) }
                    )
                }
            }

            Text("HUMAN BODY LANGUAGE", style = MaterialTheme.typography.labelLarge)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                bodyLanguageActions.forEach { action ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedBodyLanguage == action,
                            onClick = { selectedBodyLanguage = action }
                        )
                        Text(action, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }

            Text("FACE EXPRESSIONS", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(faceExpressions) { expression ->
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
