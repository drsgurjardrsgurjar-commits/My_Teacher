package `in`.myteacher.app

import android.content.ContentValues
import android.Manifest
import android.content.pm.PackageManager
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import androidx.core.content.ContextCompat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import android.view.PixelCopy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import android.os.HandlerThread

import android.net.Uri
import android.media.AudioAttributes
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.VideoView
import androidx.compose.foundation.Canvas
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.os.Handler
import android.os.Looper
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import coil.compose.AsyncImage
import io.github.sceneview.SurfaceType
import io.github.sceneview.SceneView
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.node.ModelNode
import io.github.sceneview.math.Rotation
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.collect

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
        "बोर्ड पर लिखने का अभिनय" -> listOf(
            JointMotion("RightArm",2,-20f), JointMotion("RightForeArm",2,-25f), JointMotion("RightHand",2,8f),
            JointMotion("RightHandThumb1",2,-10f), JointMotion("RightHandThumb2",2,-7f),
            JointMotion("RightHandIndex1",2,9f), JointMotion("RightHandIndex2",2,7f),
            JointMotion("RightHandMiddle1",2,4f)
        )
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

private fun speechVisemeFor(text: String): Int {
    val ch = text.firstOrNull { it.isLetter() }?.lowercaseChar() ?: return 20
    return when (ch) {
        'a', 'आ', 'अ', 'ा', 'ॅ' -> 29
        'e', 'i', 'ई', 'इ', 'ि', 'ी', 'े', 'ै' -> 30
        'o', 'u', 'ऊ', 'उ', 'ु', 'ू', 'ो', 'ौ' -> 32
        'm', 'b', 'p', 'म', 'ब', 'प' -> 33
        'f', 'v', 'फ', 'व' -> 31
        else -> 20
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


private data class LessonScriptEvent(
    val timeSeconds: Long,
    val dialogue: String,
    val expression: String = "neutral",
    val gesture: String = "",
    val gaze: String = "camera",
    val camera: String = "wide",
    val boardAction: String = "",
    val boardText: String = "",
    val target: String = "",
    val colour: String = "",
    val media: String = "",
    val pageNumber: Int? = null,
    val pageCount: Int? = null,
    val boardLayout: String = "",
    val mediaUri: String = "",
    val voice: String = "",
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val voiceVolume: Float = 1.0f,
    val pauseBeforeMs: Long = 0L,
    val delivery: String = "natural",
    val voiceName: String = "",
    val value: String = "",
    val value2: String = "",
    val boardIndex: Int = -1,
    val teacher: String = "",
    val strokePoints: List<Offset> = emptyList(),
    val strokeDurationMs: Long = 1200L
)

private fun parseLessonScript(source: String): Pair<String, List<LessonScriptEvent>> {
    val root = JSONObject(source)
    val lesson = root.optString("lesson", "Untitled lesson")
    val array = root.optJSONArray("events") ?: JSONArray()
    val events = (0 until array.length()).map { index ->
        val item = array.getJSONObject(index)
        LessonScriptEvent(
            timeSeconds = item.optLong("time", 0L).coerceAtLeast(0L),
            dialogue = item.optString("dialogue", ""),
            expression = item.optString("expression", "neutral"),
            gesture = item.optString("gesture", ""),
            gaze = item.optString("gaze", "camera"),
            camera = item.optString("camera", "wide"),
            boardAction = item.optString("board_action", ""),
            boardText = item.optString("board_text", ""),
            target = item.optString("target", ""),
            colour = item.optString("colour", ""),
            media = item.optString("media", ""),
            pageNumber = if (item.has("page_number")) item.optInt("page_number", 0).coerceAtLeast(0) else null,
            pageCount = if (item.has("page_count")) item.optInt("page_count", 1).coerceAtLeast(1) else null,
            boardLayout = item.optString("board_layout", ""),
            mediaUri = item.optString("media_uri", ""),
            voice = item.optString("voice", ""),
            voiceSpeed = item.optDouble("voice_speed", 1.0).toFloat().coerceIn(0.5f, 2.0f),
            voicePitch = item.optDouble("voice_pitch", 1.0).toFloat().coerceIn(0.5f, 2.0f),
            voiceVolume = item.optDouble("voice_volume", 1.0).toFloat().coerceIn(0.0f, 1.0f),
            pauseBeforeMs = item.optLong("pause_before_ms", 0L).coerceIn(0L, 10_000L),
            delivery = item.optString("delivery", "natural"),
            voiceName = item.optString("voice_name", ""),
            value = item.optString("value", ""),
            value2 = item.optString("value2", ""),
            boardIndex = item.optInt("board_index", -1),
            teacher = item.optString("teacher", if (item.has("teacher_visible")) { if (item.optBoolean("teacher_visible")) "on" else "off" } else ""),
            strokePoints = item.optJSONArray("stroke_points")?.let { points ->
                (0 until points.length()).mapNotNull { pointIndex ->
                    val pair = points.optJSONArray(pointIndex) ?: return@mapNotNull null
                    if (pair.length() < 2) return@mapNotNull null
                    val x = pair.optDouble(0, Double.NaN).toFloat()
                    val y = pair.optDouble(1, Double.NaN).toFloat()
                    if (x.isFinite() && y.isFinite()) Offset(x.coerceIn(0f, 500f), y.coerceIn(0f, 400f)) else null
                }
            } ?: emptyList(),
            strokeDurationMs = item.optLong("stroke_duration_ms", 1200L).coerceIn(100L, 120_000L)
        )
    }
    return lesson to events
}

private fun scriptExpression(value: String): String = when (value.trim().lowercase(Locale.ROOT)) {
    "smile", "smiling" -> "Smiling"
    "focused", "serious" -> "Serious"
    "happy" -> "Happy"
    "laugh", "laughing" -> "Laugh"
    "sad" -> "Sad"
    "cry", "crying" -> "Crying"
    "pain", "hurt" -> "Pain"
    "angry", "anger" -> "Angry"
    "confused", "confusion" -> "Confused"
    "surprised", "surprise" -> "Surprised"
    "fear", "afraid" -> "Fear"
    "disgusted", "disgust" -> "Disgusted"
    "contempt" -> "Contempt"
    "smirk" -> "Smirk"
    "flirty" -> "Flirty"
    "scream", "shout" -> "Scream"
    "tired" -> "Tired"
    "bored" -> "Bored"
    "shy" -> "Shy"
    "thinking" -> "Thinking"
    "explaining" -> "Explaining"
    "motivating" -> "Motivating"
    "normal", "neutral", "" -> "Neutral"
    else -> "Neutral"
}

private fun scriptGesture(value: String): String? = when (value.trim().lowercase(Locale.ROOT)) {
    "welcome", "open_palms", "explain_open" -> "हथेली खोलकर समझाना"
    "point_right", "point", "point_image", "point_at_board" -> "फोटो के हिस्से की तरफ इशारा"
    "count", "counting" -> "हाथ से गिनती करना"
    "nod", "head_nod" -> "सिर हिलाना"
    "thumbs_up", "agree" -> "सहमति दिखाना"
    "write", "writing", "write_on_board" -> "बोर्ड पर लिखने का अभिनय"
    "talk", "explain", "talk_with_hands" -> "दोनों हाथों से समझाना"
    "point_one_hand" -> "एक हाथ से इशारा"
    "listen", "question_pause" -> "सवाल पूछते समय रुकना"
    "listen_answer" -> "जवाब सुनने वाला भाव"
    "walk_and_talk" -> "चलते हुए समझाना"
    "natural_motion" -> "बोलते समय प्राकृतिक शरीर की गति"
    else -> null
}

private fun scriptGaze(value: String): String? = when (value.trim().lowercase(Locale.ROOT)) {
    "board", "toward_board", "look_board" -> "बोर्ड की तरफ देखना"
    "camera", "students", "student", "audience" -> "Camera की तरफ देखना"
    "listen", "student_answer" -> "विद्यार्थी की तरफ देखना"
    else -> null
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
    selectedBodyLanguage: String?,
    isTalking: Boolean = false,
    speechViseme: Int = 20,
    modifier: Modifier = Modifier
) {
    val modelNode = remember { mutableStateOf<ModelNode?>(null) }

    Box(
        modifier,
        contentAlignment = Alignment.BottomCenter
    ) {
        SceneView(
            modifier = Modifier.fillMaxSize(),
            surfaceType = SurfaceType.TextureSurface,
            isOpaque = false
        ) {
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
            "Writing" -> node.playAnimation("Write on the board", loop = true)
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
    LaunchedEffect(modelNode.value, selectedExpression, selectedPoint, isTalking, speechViseme) {
        val node = modelNode.value ?: return@LaunchedEffect
        val base = expressionWeights(selectedExpression)
        val talking = isTalking || selectedPoint == "Mouth movement" ||
            selectedPoint == "Jaw movement" || selectedPoint == "Face Rig"
        var lastBlink = 0L
        val startedAt = System.currentTimeMillis()
        while (isActive) {
            val now = System.currentTimeMillis()
            val frame = base.copyOf()
            if (talking) {
                frame[11] = 0.32f
                frame[speechViseme] = if (speechViseme == 20) 0.38f else 0.68f
            }
            if (selectedPoint == "Eyebrow movement") {
                val brow = (kotlin.math.sin((now - startedAt) / 360.0) * 0.22 + 0.28).toFloat()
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

private enum class BoardAssetKind { IMAGE, VIDEO, PDF_PAGE, TEXT }

private data class BoardStroke(val points: List<Offset>, val color: Color = Color.Black, val width: Float = 4f, val pageNumber: Int = 0)

// Distance from a pointer to a line segment, so erasing works even between sampled points.
private fun distanceToSegment(point: Offset, start: Offset, end: Offset): Float {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val lengthSquared = dx * dx + dy * dy
    if (lengthSquared <= 0.0001f) return (point - start).getDistance()
    val projection = (((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSquared).coerceIn(0f, 1f)
    val closest = Offset(start.x + projection * dx, start.y + projection * dy)
    return (point - closest).getDistance()
}

// Remove only the portion under the eraser and keep the untouched stroke segments.
private fun eraseStrokeAt(stroke: BoardStroke, pointer: Offset, radius: Float): List<BoardStroke> {
    if (stroke.points.isEmpty()) return emptyList()
    val hitRadius = radius + stroke.width / 2f
    if (stroke.points.size == 1) {
        return if ((stroke.points.first() - pointer).getDistance() <= hitRadius) emptyList() else listOf(stroke)
    }
    val keptSegments = mutableListOf<BoardStroke>()
    var current = mutableListOf<Offset>()
    fun flush() {
        if (current.size > 1) keptSegments.add(stroke.copy(points = current.toList()))
        current = mutableListOf()
    }
    stroke.points.zipWithNext().forEach { (start, end) ->
        val length = (end - start).getDistance()
        val steps = kotlin.math.ceil(length / (hitRadius / 2f).coerceAtLeast(2f)).toInt().coerceAtLeast(1)
        for (step in 0..steps) {
            val t = step.toFloat() / steps
            val point = Offset(start.x + (end.x - start.x) * t, start.y + (end.y - start.y) * t)
            if ((point - pointer).getDistance() > hitRadius) {
                if (current.isEmpty() || (current.last() - point).getDistance() > 0.5f) current.add(point)
            } else {
                flush()
            }
        }
    }
    flush()
    return keptSegments
}

private data class BoardAsset(
    val id: String,
    val uri: Uri,
    val kind: BoardAssetKind,
    val pdfPage: Int = 0,
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val locked: Boolean = false,
    val caption: String = "",
    val cropped: Boolean = false,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val pageNumber: Int = 0,
    val groupId: String? = null,
    val textSizeSp: Float = 22f,
    val textColorArgb: Int = android.graphics.Color.BLACK,
    val textBackgroundArgb: Int = android.graphics.Color.WHITE,
    val revealText: Boolean = false
)

private fun pdfPageCount(context: android.content.Context, uri: Uri): Int {
    val descriptor = if (uri.scheme == "file") {
        ParcelFileDescriptor.open(File(uri.path ?: return 0), ParcelFileDescriptor.MODE_READ_ONLY)
    } else context.contentResolver.openFileDescriptor(uri, "r") ?: return 0
    descriptor.use { parcel -> PdfRenderer(parcel).use { renderer -> renderer.pageCount } }
}

private fun renderPdfPage(context: android.content.Context, uri: Uri, pageIndex: Int): Bitmap? {
    val descriptor = if (uri.scheme == "file") {
        ParcelFileDescriptor.open(File(uri.path ?: return null), ParcelFileDescriptor.MODE_READ_ONLY)
    } else context.contentResolver.openFileDescriptor(uri, "r") ?: return null
    descriptor.use { parcel ->
        PdfRenderer(parcel).use { renderer ->
            if (pageIndex !in 0 until renderer.pageCount) return null
            renderer.openPage(pageIndex).use { page ->
                // Render only the visible page. Rendering every page at import time can
                // allocate hundreds of MB and terminate the app on ordinary phones.
                val width = 1000
                val height = (width.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }
    }
}

@Composable
private fun BoardAssetView(asset: BoardAsset, pdfBitmaps: Map<String, List<Bitmap>>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val pdfBitmap by produceState<Bitmap?>(
        initialValue = pdfBitmaps[asset.uri.toString()]?.getOrNull(asset.pdfPage),
        key1 = asset.uri, key2 = asset.pdfPage
    ) {
        if (value == null && asset.kind == BoardAssetKind.PDF_PAGE) {
            value = withContext(Dispatchers.IO) {
                runCatching { renderPdfPage(context, asset.uri, asset.pdfPage) }.getOrNull()
            }
        }
    }
    var revealedCharacters by remember(asset.id, asset.caption) { mutableIntStateOf(if (asset.revealText) 0 else asset.caption.length) }
    LaunchedEffect(asset.id, asset.caption, asset.revealText) {
        if (asset.revealText) {
            revealedCharacters = 0
            while (revealedCharacters < asset.caption.length) {
                revealedCharacters = (revealedCharacters + 1).coerceAtMost(asset.caption.length)
                delay(28L)
            }
        } else revealedCharacters = asset.caption.length
    }
    when (asset.kind) {
        BoardAssetKind.IMAGE -> {
            val bitmap = remember(asset.uri, asset.cropLeft, asset.cropTop, asset.cropRight, asset.cropBottom) {
                runCatching {
                    // Decode large phone photos at a bounded resolution to avoid OOM/app exit.
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(asset.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    var sample = 1
                    while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2
                    val options = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
                    val source = context.contentResolver.openInputStream(asset.uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                    if (source == null) null else {
                        val left = (source.width * asset.cropLeft).toInt().coerceIn(0, source.width - 1)
                        val top = (source.height * asset.cropTop).toInt().coerceIn(0, source.height - 1)
                        val right = (source.width * asset.cropRight).toInt().coerceIn(left + 1, source.width)
                        val bottom = (source.height * asset.cropBottom).toInt().coerceIn(top + 1, source.height)
                        Bitmap.createBitmap(source, left, top, right - left, bottom - top).also { if (it !== source) source.recycle() }
                    }
                }.getOrNull()
            }
            if (bitmap != null) androidx.compose.foundation.Image(bitmap.asImageBitmap(), asset.caption, modifier, contentScale = ContentScale.Fit)
            else AsyncImage(asset.uri, asset.caption, modifier, contentScale = ContentScale.Fit)
        }
        BoardAssetKind.VIDEO -> AndroidView(
            factory = { context -> VideoView(context).apply {
                setVideoURI(asset.uri)
                setOnPreparedListener { player -> player.isLooping = true; start() }
                setOnErrorListener { _, _, _ -> true }
            } },
            modifier = modifier
        )
        BoardAssetKind.PDF_PAGE -> {
            if (pdfBitmap != null) androidx.compose.foundation.Image(pdfBitmap!!.asImageBitmap(), asset.caption, modifier, contentScale = ContentScale.Fit)
                else Box(modifier, contentAlignment = Alignment.Center) { Text("PDF page loading…", color = Color.DarkGray) }
        }
        BoardAssetKind.TEXT -> Box(modifier.background(Color(asset.textBackgroundArgb)).padding(8.dp), contentAlignment = Alignment.CenterStart) { Text(asset.caption.take(revealedCharacters), color = Color(asset.textColorArgb), fontSize = asset.textSizeSp.sp) }
    }
}

@Composable
private fun DigitalClassroomBoard(teacherPoint: String = "Full body", teacherExpression: String = "Neutral", teacherAction: String? = null, scriptEvent: LessonScriptEvent? = null, scriptEventKey: Int = 0, teacherTalking: Boolean = false, speechViseme: Int = 20, teacherVisible: Boolean = true, modifier: Modifier = Modifier, onBoardBoundsChanged: (android.graphics.Rect) -> Unit = {}) {
    val context = LocalContext.current
    val boards = remember { mutableStateListOf(mutableStateListOf<BoardAsset>()) }
    var boardIndex by remember { mutableIntStateOf(0) }
    var pageNumber by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(1) }
    val assets = boards[boardIndex]
    val pageAssets = assets.filter { it.pageNumber == pageNumber }

    val pdfBitmaps = remember { mutableStateMapOf<String, List<Bitmap>>() }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var scriptTargetId by remember { mutableStateOf<String?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }
    var multiSelect by remember { mutableStateOf(false) }
    var copiedAsset by remember { mutableStateOf<BoardAsset?>(null) }
    var copiedInk by remember { mutableStateOf<List<BoardStroke>>(emptyList()) }
    var fullScreen by remember { mutableStateOf(false) }
    var boardZoom by remember { mutableFloatStateOf(1f) }
    var boardPanX by remember { mutableFloatStateOf(0f) }
    var boardPanY by remember { mutableFloatStateOf(0f) }
    var showTextDialog by remember { mutableStateOf(false) }
    var showFormulaDialog by remember { mutableStateOf(false) }
    var showGeometryDialog by remember { mutableStateOf(false) }
    var showGraphDialog by remember { mutableStateOf(false) }
    var showScienceDialog by remember { mutableStateOf(false) }
    var showHumanBodyDialog by remember { mutableStateOf(false) }
    var showMapDialog by remember { mutableStateOf(false) }
    var mapChoice by remember { mutableStateOf("World Map") }
    var showTimelineDialog by remember { mutableStateOf(false) }
    var humanBodyChoice by remember { mutableStateOf("Human Body") }
    var scienceChoice by remember { mutableStateOf("Atom") }
    var graphSlopeDraft by remember { mutableStateOf("1") }
    var graphInterceptDraft by remember { mutableStateOf("0") }
    var geometryChoice by remember { mutableStateOf("Triangle (ABC)") }
    var formulaDraft by remember { mutableStateOf("") }
    var textDraft by remember { mutableStateOf("") }
    var textSizeSp by remember { mutableFloatStateOf(22f) }
    var textColorArgb by remember { mutableIntStateOf(android.graphics.Color.BLACK) }
    var textBackgroundArgb by remember { mutableIntStateOf(android.graphics.Color.WHITE) }
    var cropMode by remember { mutableStateOf(false) }
    var drawTool by remember { mutableStateOf("SELECT") }
    var selectedInkColor by remember { mutableStateOf(Color.Black) }
    var inkHex by remember { mutableStateOf("#111111") }
    var inkWidth by remember { mutableFloatStateOf(4f) }
    var inkAlpha by remember { mutableFloatStateOf(1f) }
    val strokes = remember { mutableStateListOf<BoardStroke>() }
    val thumbnailPageCount = maxOf(pageCount, pageNumber + 1, (assets.maxOfOrNull { it.pageNumber } ?: -1) + 1, (strokes.maxOfOrNull { it.pageNumber } ?: -1) + 1)
    val inkUndo = remember { mutableStateListOf<List<BoardStroke>>() }
    val inkRedo = remember { mutableStateListOf<List<BoardStroke>>() }
    fun snapshotInk() { inkUndo.add(strokes.toList()); if (inkUndo.size > 40) inkUndo.removeAt(0); inkRedo.clear() }
    fun undoInk() { if (inkUndo.isNotEmpty()) { inkRedo.add(strokes.toList()); val old = inkUndo.removeAt(inkUndo.lastIndex); strokes.clear(); strokes.addAll(old) } }
    fun redoInk() { if (inkRedo.isNotEmpty()) { inkUndo.add(strokes.toList()); val next = inkRedo.removeAt(inkRedo.lastIndex); strokes.clear(); strokes.addAll(next) } }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var shapeStart by remember { mutableStateOf<Offset?>(null) }
    var shapeEnd by remember { mutableStateOf<Offset?>(null) }
    val undo = remember { mutableStateListOf<List<BoardAsset>>() }
    val redo = remember { mutableStateListOf<List<BoardAsset>>() }
    var restored by remember { mutableStateOf(false) }

    fun snapshot() { undo.add(assets.toList()); if (undo.size > 40) undo.removeAt(0); redo.clear() }
    fun updateAsset(id: String, transform: (BoardAsset) -> BoardAsset) {
        val index = assets.indexOfFirst { it.id == id }
        if (index >= 0 && !assets[index].locked) { snapshot(); assets[index] = transform(assets[index]) }
    }
    fun addAsset(uri: Uri, kind: BoardAssetKind) {
        snapshot()
        if (kind == BoardAssetKind.PDF_PAGE) {
            // Keep an app-private copy so the PDF remains readable after provider permissions expire.
            val localPdf = runCatching {
                val folder = File(context.filesDir, "pdf_sources").apply { mkdirs() }
                val target = File(folder, "${java.util.UUID.randomUUID()}.pdf")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Cannot read selected PDF")
                Uri.fromFile(target)
            }.getOrElse { uri }
            val pageTotal = runCatching { pdfPageCount(context, localPdf) }.getOrDefault(0)
            require(pageTotal > 0) { "PDF खुल नहीं सकी या उसमें कोई page नहीं है" }
            (0 until pageTotal).forEach { page ->
                assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), localPdf, kind, page, caption = "PDF page ${page + 1}", pageNumber = page))
            }
        } else assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), uri, kind, caption = kind.name, pageNumber = pageNumber))
        selectedId = assets.lastOrNull()?.id
    }


        fun performScriptFormula() {
            if (formulaDraft.isNotBlank()) {
                snapshot()
                val item = BoardAsset(java.util.UUID.randomUUID().toString(), Uri.EMPTY, BoardAssetKind.TEXT,
                    x = 40f, y = 40f, caption = formulaDraft, pageNumber = pageNumber,
                    textSizeSp = 28f, textColorArgb = android.graphics.Color.BLACK,
                    textBackgroundArgb = android.graphics.Color.TRANSPARENT)
                assets.add(item)
                selectedId = item.id
            }
            showFormulaDialog = false
        
    }

    fun performScriptGeometry() {
            snapshotInk()
            snapshot()
            val blue = Color(0xFF1565C0)
            val a = Offset(110f, 300f); val b = Offset(390f, 300f); val c = Offset(250f, 75f)
            val paths: List<List<Offset>> = when (geometryChoice) {
                "Triangle (ABC)" -> listOf(listOf(a,b,c,a))
                "Right angle (90°)" -> listOf(listOf(Offset(120f,310f),Offset(120f,100f),Offset(360f,100f)), listOf(Offset(120f,270f),Offset(160f,270f),Offset(160f,310f)))
                "Parallel lines" -> listOf(listOf(Offset(90f,150f),Offset(420f,150f)), listOf(Offset(90f,280f),Offset(420f,280f)), listOf(Offset(180f,100f),Offset(240f,330f)))
                "Angle (∠ABC)" -> listOf(listOf(Offset(130f,300f),Offset(250f,300f),Offset(370f,110f)), (0..24).map { n -> val t=n/24f; val angle=t * (-Math.PI/3.0); Offset(250f+55f*kotlin.math.cos(angle).toFloat(),300f+55f*kotlin.math.sin(angle).toFloat()) })
                else -> listOf((0..72).map { n -> val angle=n*2.0*Math.PI/72.0; Offset(250f+115f*kotlin.math.cos(angle).toFloat(),190f+115f*kotlin.math.sin(angle).toFloat()) }, listOf(Offset(250f,190f),Offset(365f,190f)))
            }
            paths.forEach { points -> if (points.size > 1) strokes.add(BoardStroke(points, blue, 4f, pageNumber)) }
            val labels = when (geometryChoice) {
                "Triangle (ABC)" -> listOf("A" to Offset(90f,300f), "B" to Offset(395f,300f), "C" to Offset(250f,45f))
                "Right angle (90°)" -> listOf("90°" to Offset(165f,275f))
                "Parallel lines" -> listOf("l" to Offset(70f,140f), "m" to Offset(70f,270f))
                "Angle (∠ABC)" -> listOf("B" to Offset(235f,315f), "A" to Offset(115f,305f), "C" to Offset(375f,90f))
                else -> listOf("O" to Offset(260f,195f), "r" to Offset(305f,165f))
            }
            labels.forEach { (label, pos) -> assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), Uri.EMPTY, BoardAssetKind.TEXT, x=pos.x, y=pos.y, caption=label, pageNumber=pageNumber, textSizeSp=20f, textColorArgb=blue.toArgb(), textBackgroundArgb=android.graphics.Color.TRANSPARENT)) }
            selectedId = assets.lastOrNull()?.id
            showGeometryDialog = false
        
    }

    fun performScriptGraph() {
                val m = graphSlopeDraft.toFloatOrNull() ?: 1f
                val c = graphInterceptDraft.toFloatOrNull() ?: 0f
                snapshotInk()
                snapshot()
                val left = 55f; val right = 455f; val top = 65f; val bottom = 365f
                fun px(x: Float) = left + (x + 10f) / 20f * (right - left)
                fun py(y: Float) = bottom - (y + 10f) / 20f * (bottom - top)
                val gridColor = Color(0xFFB0BEC5)
                for (tick in -10..10) {
                    val x = px(tick.toFloat())
                    val y = py(tick.toFloat())
                    strokes.add(BoardStroke(listOf(Offset(x, top), Offset(x, bottom)), gridColor.copy(alpha = 0.45f), 1f, pageNumber))
                    strokes.add(BoardStroke(listOf(Offset(left, y), Offset(right, y)), gridColor.copy(alpha = 0.45f), 1f, pageNumber))
                }
                strokes.add(BoardStroke(listOf(Offset(left, py(0f)), Offset(right, py(0f))), Color.DarkGray, 3f, pageNumber))
                strokes.add(BoardStroke(listOf(Offset(px(0f), top), Offset(px(0f), bottom)), Color.DarkGray, 3f, pageNumber))
                val graphPoints = (0..200).map { index ->
                    val x = -10f + index / 10f
                    Offset(px(x), py((m * x + c).coerceIn(-10f, 10f)))
                }
                strokes.add(BoardStroke(graphPoints, Color(0xFFD32F2F), 5f, pageNumber))
                val label = "y = " + m + "x + (" + c + ")"
                assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), Uri.EMPTY, BoardAssetKind.TEXT,
                    x = 65f, y = 22f, caption = label, pageNumber = pageNumber, textSizeSp = 18f,
                    textColorArgb = android.graphics.Color.BLACK, textBackgroundArgb = android.graphics.Color.TRANSPARENT))
                selectedId = assets.last().id
                showGraphDialog = false
            
    }

    fun performScriptScience() {
            snapshotInk()
            snapshot()
            val blue = Color(0xFF1565C0)
            val green = Color(0xFF2E7D32)
            val red = Color(0xFFD32F2F)
            val orange = Color(0xFFEF6C00)
            fun line(points: List<Offset>, color: Color = blue, width: Float = 4f) {
                if (points.size > 1) strokes.add(BoardStroke(points, color, width, pageNumber))
            }
            fun circle(cx: Float, cy: Float, rx: Float, ry: Float = rx, color: Color = blue) {
                val pts = (0..72).map { n ->
                    val a = n * 2.0 * Math.PI / 72.0
                    Offset(cx + rx * kotlin.math.cos(a).toFloat(), cy + ry * kotlin.math.sin(a).toFloat())
                }
                line(pts, color)
            }
            fun label(value: String, x: Float, y: Float, color: Color = Color.Black) {
                assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), Uri.EMPTY, BoardAssetKind.TEXT,
                    x=x, y=y, caption=value, pageNumber=pageNumber, textSizeSp=17f,
                    textColorArgb=color.toArgb(), textBackgroundArgb=android.graphics.Color.TRANSPARENT))
            }
            when (scienceChoice) {
                "Atom" -> {
                    circle(245f, 205f, 18f, 18f, red)
                    listOf(0.0, Math.PI/3.0, -Math.PI/3.0).forEach { angle ->
                        val pts=(0..100).map { n ->
                            val t=n*2.0*Math.PI/100.0
                            val x=105f*kotlin.math.cos(t).toFloat()
                            val y=45f*kotlin.math.sin(t).toFloat()
                            Offset(245f+x*kotlin.math.cos(angle).toFloat()-y*kotlin.math.sin(angle).toFloat(),
                                205f+x*kotlin.math.sin(angle).toFloat()+y*kotlin.math.cos(angle).toFloat())
                        }
                        line(pts, blue, 3f)
                    }
                    circle(245f,160f,6f,6f,green); circle(140f,205f,6f,6f,green); circle(350f,205f,6f,6f,green)
                    label("Nucleus",270f,190f); label("Electron",365f,190f); label("Electron shells",90f,275f)
                }
                "Plant Cell" -> {
                    line(listOf(Offset(100f,85f),Offset(390f,85f),Offset(420f,120f),Offset(420f,300f),Offset(390f,335f),Offset(100f,335f),Offset(70f,300f),Offset(70f,120f),Offset(100f,85f)), green, 6f)
                    line(listOf(Offset(112f,110f),Offset(380f,110f),Offset(395f,130f),Offset(395f,290f),Offset(380f,310f),Offset(112f,310f),Offset(95f,290f),Offset(95f,130f),Offset(112f,110f)), blue, 3f)
                    circle(165f,185f,35f,30f,red)
                    circle(165f,185f,9f,9f,orange)
                    line(listOf(Offset(220f,135f),Offset(340f,135f),Offset(365f,165f),Offset(340f,265f),Offset(220f,265f),Offset(195f,235f),Offset(220f,135f)), blue, 3f)
                    listOf(Offset(270f,105f),Offset(330f,295f),Offset(120f,265f)).forEach { p -> circle(p.x,p.y,13f,9f,green) }
                    label("Cell wall",75f,45f,green); label("Nucleus",115f,225f,red); label("Vacuole",270f,205f); label("Chloroplast",330f,315f,green)
                }
                "Water Cycle" -> {
                    circle(105f,105f,32f,32f,orange)
                    val cloud = listOf(Offset(235f,125f),Offset(275f,100f),Offset(315f,125f),Offset(350f,125f))
                    cloud.forEach { circle(it.x,it.y,25f,19f,blue) }
                    line(listOf(Offset(210f,140f),Offset(365f,140f)),blue,4f)
                    for (x in listOf(250f,290f,330f)) line(listOf(Offset(x,165f),Offset(x-10f,205f)),blue,3f)
                    line(listOf(Offset(70f,300f),Offset(420f,300f)),green,5f)
                    line(listOf(Offset(120f,285f),Offset(150f,240f),Offset(180f,200f),Offset(210f,165f)),red,4f)
                    line(listOf(Offset(390f,155f),Offset(410f,205f),Offset(390f,260f),Offset(350f,285f)),blue,4f)
                    label("Sun",75f,55f,orange); label("Condensation",250f,55f); label("Precipitation",335f,215f,blue)
                    label("Evaporation",115f,205f,red); label("Collection",205f,310f,green)
                }
                else -> {
                    line(listOf(Offset(95f,130f),Offset(95f,260f),Offset(160f,260f)),blue,4f)
                    line(listOf(Offset(160f,130f),Offset(160f,260f)),red,5f)
                    line(listOf(Offset(95f,170f),Offset(160f,170f)),red,5f)
                    line(listOf(Offset(160f,195f),Offset(225f,195f),Offset(245f,175f),Offset(265f,215f),Offset(285f,175f),Offset(305f,215f),Offset(325f,195f),Offset(365f,195f)),blue,4f)
                    circle(385f,195f,30f,30f,orange)
                    line(listOf(Offset(365f,195f),Offset(415f,195f)),orange,3f)
                    line(listOf(Offset(385f,165f),Offset(385f,225f)),orange,3f)
                    label("Battery",85f,95f,red); label("Resistor",240f,135f); label("Bulb",365f,235f,orange)
                    label("+",105f,175f,Color.Black); label("−",135f,220f,Color.Black)
                }
            }
            selectedId = assets.lastOrNull()?.id
            showScienceDialog = false
        
    }

    fun performScriptHumanBody() {
            snapshotInk()
            snapshot()
            val blue = Color(0xFF1565C0)
            val red = Color(0xFFD32F2F)
            val green = Color(0xFF2E7D32)
            val orange = Color(0xFFEF6C00)
            fun line(points: List<Offset>, color: Color = blue, width: Float = 4f) {
                if (points.size > 1) strokes.add(BoardStroke(points, color, width, pageNumber))
            }
            fun circle(cx: Float, cy: Float, rx: Float, ry: Float = rx, color: Color = blue) {
                val pts=(0..64).map { n -> val a=n*2.0*Math.PI/64.0; Offset(cx+rx*kotlin.math.cos(a).toFloat(),cy+ry*kotlin.math.sin(a).toFloat()) }
                line(pts,color)
            }
            fun label(value: String, x: Float, y: Float, color: Color = Color.Black) {
                assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), Uri.EMPTY, BoardAssetKind.TEXT,
                    x=x,y=y,caption=value,pageNumber=pageNumber,textSizeSp=16f,
                    textColorArgb=color.toArgb(),textBackgroundArgb=android.graphics.Color.TRANSPARENT))
            }
            // Common simplified human silhouette
            when (humanBodyChoice) {
                "Human Body" -> {
                    circle(250f,82f,35f,35f,orange)
                    line(listOf(Offset(250f,118f),Offset(250f,245f)),blue,7f)
                    line(listOf(Offset(250f,145f),Offset(175f,205f),Offset(135f,285f)),blue,7f)
                    line(listOf(Offset(250f,145f),Offset(325f,205f),Offset(365f,285f)),blue,7f)
                    line(listOf(Offset(250f,245f),Offset(205f,330f),Offset(185f,390f)),blue,7f)
                    line(listOf(Offset(250f,245f),Offset(295f,330f),Offset(315f,390f)),blue,7f)
                    label("Head",300f,65f); label("Torso",300f,165f); label("Arms",95f,215f); label("Legs",325f,345f)
                }
                "Digestive System" -> {
                    circle(250f,82f,30f,30f,orange)
                    line(listOf(Offset(250f,115f),Offset(250f,150f)),blue,5f)
                    line(listOf(Offset(205f,145f),Offset(295f,145f),Offset(315f,280f),Offset(185f,280f),Offset(205f,145f)),blue,3f)
                    line(listOf(Offset(250f,150f),Offset(250f,185f),Offset(230f,205f)),orange,5f)
                    line(listOf(Offset(230f,205f),Offset(270f,205f),Offset(275f,235f),Offset(225f,235f),Offset(230f,205f)),orange,5f)
                    (0..4).forEach { n -> line(listOf(Offset(220f,245f+n*7f),Offset(280f,245f+n*7f)),green,3f) }
                    line(listOf(Offset(250f,280f),Offset(250f,315f)),red,4f)
                    label("Mouth / Oesophagus",310f,125f); label("Stomach",300f,205f,orange); label("Small intestine",65f,255f,green); label("Large intestine",300f,270f)
                }
                "Respiratory System" -> {
                    line(listOf(Offset(250f,110f),Offset(250f,175f),Offset(230f,195f)),blue,6f)
                    line(listOf(Offset(250f,175f),Offset(270f,195f)),blue,6f)
                    circle(205f,235f,48f,75f,red); circle(295f,235f,48f,75f,red)
                    line(listOf(Offset(230f,195f),Offset(205f,190f)),blue,4f)
                    line(listOf(Offset(270f,195f),Offset(295f,190f)),blue,4f)
                    for (n in 0..4) {
                        line(listOf(Offset(250f,205f+n*18f),Offset(205f,205f+n*18f)),blue,2f)
                        line(listOf(Offset(250f,205f+n*18f),Offset(295f,205f+n*18f)),blue,2f)
                    }
                    line(listOf(Offset(160f,320f),Offset(340f,320f)),green,4f)
                    label("Trachea",285f,145f); label("Right lung",75f,220f,red); label("Left lung",330f,220f,red); label("Diaphragm",185f,330f,green)
                }
                "Circulatory System" -> {
                    circle(250f,82f,30f,30f,orange)
                    line(listOf(Offset(250f,115f),Offset(250f,330f)),blue,3f)
                    line(listOf(Offset(250f,155f),Offset(175f,205f),Offset(150f,285f)),red,4f)
                    line(listOf(Offset(250f,155f),Offset(325f,205f),Offset(350f,285f)),red,4f)
                    line(listOf(Offset(250f,300f),Offset(205f,355f),Offset(195f,395f)),blue,4f)
                    line(listOf(Offset(250f,300f),Offset(295f,355f),Offset(305f,395f)),blue,4f)
                    circle(250f,205f,24f,28f,red)
                    line(listOf(Offset(250f,180f),Offset(235f,160f)),red,3f)
                    line(listOf(Offset(250f,180f),Offset(265f,160f)),red,3f)
                    label("Heart",285f,190f,red); label("Arteries",85f,220f,red); label("Veins",355f,250f,blue)
                }
                else -> {
                    circle(250f,82f,30f,30f,orange)
                    line(listOf(Offset(250f,115f),Offset(250f,330f)),blue,6f)
                    line(listOf(Offset(250f,145f),Offset(175f,205f),Offset(145f,285f)),blue,5f)
                    line(listOf(Offset(250f,145f),Offset(325f,205f),Offset(355f,285f)),blue,5f)
                    line(listOf(Offset(250f,330f),Offset(205f,385f)),blue,6f)
                    line(listOf(Offset(250f,330f),Offset(295f,385f)),blue,6f)
                    listOf(140f,190f,240f,290f).forEach { y -> line(listOf(Offset(225f,y),Offset(275f,y)),red,3f) }
                    line(listOf(Offset(250f,115f),Offset(250f,330f)),red,4f)
                    label("Skull",300f,70f); label("Rib cage",300f,190f); label("Spine",100f,215f); label("Pelvis",290f,300f)
                }
            }
            selectedId = assets.lastOrNull()?.id
            showHumanBodyDialog = false
        
    }

    fun performScriptMap() {
            snapshotInk()
            snapshot()
            val blue = Color(0xFF1565C0)
            val green = Color(0xFF2E7D32)
            val orange = Color(0xFFEF6C00)
            val red = Color(0xFFD32F2F)
            fun line(points: List<Offset>, color: Color = blue, width: Float = 4f) {
                if (points.size > 1) strokes.add(BoardStroke(points, color, width, pageNumber))
            }
            fun label(value: String, x: Float, y: Float, color: Color = Color.Black) {
                assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), Uri.EMPTY, BoardAssetKind.TEXT,
                    x=x, y=y, caption=value, pageNumber=pageNumber, textSizeSp=16f,
                    textColorArgb=color.toArgb(), textBackgroundArgb=android.graphics.Color.TRANSPARENT))
            }
            fun poly(points: List<Pair<Float,Float>>, color: Color = blue, width: Float = 4f) {
                line(points.map { Offset(it.first, it.second) }, color, width)
            }
            if (mapChoice == "World Map") {
                // Simplified continent silhouettes, intentionally not a precise coastline map.
                poly(listOf(70f to 115f,95f to 85f,135f to 75f,165f to 95f,180f to 130f,160f to 155f,145f to 190f,125f to 220f,110f to 195f,95f to 160f,75f to 145f,70f to 115f), green, 5f)
                poly(listOf(145f to 225f,175f to 240f,190f to 280f,180f to 330f,160f to 355f,145f to 315f,135f to 270f,145f to 225f), green, 5f)
                poly(listOf(205f to 105f,245f to 85f,290f to 95f,315f to 125f,300f to 155f,270f to 165f,250f to 195f,220f to 175f,195f to 145f,205f to 105f), green, 5f)
                poly(listOf(245f to 185f,275f to 175f,300f to 205f,295f to 260f,275f to 305f,250f to 280f,235f to 230f,245f to 185f), green, 5f)
                poly(listOf(300f to 105f,350f to 90f,400f to 110f,430f to 145f,410f to 175f,370f to 165f,345f to 185f,315f to 155f,300f to 105f), green, 5f)
                poly(listOf(365f to 265f,395f to 255f,420f to 275f,410f to 300f,380f to 305f,365f to 265f), green, 5f)
                label("N. America",65f,55f); label("S. America",125f,360f)
                label("Europe",225f,55f); label("Africa",255f,320f)
                label("Asia",365f,65f); label("Australia",365f,315f)
                line(listOf(Offset(55f,210f),Offset(445f,210f)), red, 2f)
                label("Equator",55f,215f,red)
                line(listOf(Offset(300f,55f),Offset(300f,365f)), orange, 2f)
                label("Prime Meridian",305f,365f,orange)
                label("WORLD MAP — SCHEMATIC",110f,20f,blue)
            } else {
                // Approximate mainland India outline; internal state borders are not represented.
                poly(listOf(
                    230f to 55f, 265f to 70f, 290f to 95f, 325f to 105f, 350f to 135f,
                    385f to 150f, 365f to 180f, 345f to 195f, 335f to 230f, 310f to 255f,
                    295f to 285f, 275f to 325f, 250f to 365f, 230f to 340f, 215f to 305f,
                    195f to 275f, 180f to 245f, 160f to 220f, 140f to 195f, 120f to 170f,
                    145f to 150f, 165f to 125f, 185f to 105f, 205f to 85f, 230f to 55f
                ), green, 5f)
                // North-east region shown separately to keep the simplified outline readable.
                poly(listOf(365f to 155f,395f to 145f,430f to 160f,420f to 180f,390f to 175f), green, 4f)
                label("INDIA (schematic)",45f,35f,blue)
                label("Rajasthan",65f,145f,orange)
                label("Delhi",205f,112f,red)
                label("Mumbai",105f,225f,red)
                label("Kolkata",330f,205f,red)
                label("Chennai",270f,335f,red)
                label("Bengaluru",205f,285f,red)
                label("Hyderabad",245f,235f,red)
                label("Jammu & Kashmir",65f,75f,orange)
                label("North-East",375f,115f,orange)
                label("Arabian Sea",35f,270f,blue)
                label("Bay of Bengal",350f,265f,blue)
                label("No state borders • not to scale",95f,375f,Color.DarkGray)
            }
            selectedId = assets.lastOrNull()?.id
            showMapDialog = false
        
    }

    fun performScriptTimeline() {
            snapshotInk()
            snapshot()
            val blue = Color(0xFF1565C0)
            val red = Color(0xFFD32F2F)
            val green = Color(0xFF2E7D32)
            val orange = Color(0xFFEF6C00)
            fun line(points: List<Offset>, color: Color, width: Float = 3f) {
                if (points.size > 1) strokes.add(BoardStroke(points, color, width, pageNumber))
            }
            fun label(value: String, x: Float, y: Float, color: Color = Color.Black, size: Float = 14f) {
                assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), Uri.EMPTY, BoardAssetKind.TEXT,
                    x=x, y=y, caption=value, pageNumber=pageNumber, textSizeSp=size,
                    textColorArgb=color.toArgb(), textBackgroundArgb=android.graphics.Color.TRANSPARENT))
            }
            val startX = 65f
            val endX = 445f
            val axisY = 205f
            line(listOf(Offset(startX,axisY),Offset(endX,axisY)), blue, 5f)
            val events = listOf(
                Triple("सिंधु सभ्यता","c. 2600–1900 BCE",green),
                Triple("वैदिक काल","c. 1500–600 BCE",orange),
                Triple("मौर्य साम्राज्य","322–185 BCE",red),
                Triple("गुप्त काल","c. 4th–6th CE",green),
                Triple("दिल्ली सल्तनत","1206–1526",orange),
                Triple("मुगल काल","1526–1857",red),
                Triple("1857 का विद्रोह","1857",green),
                Triple("स्वतंत्रता","1947",blue)
            )
            events.forEachIndexed { index, event ->
                val x = startX + index * ((endX-startX)/7f)
                val top = index % 2 == 0
                val stemY = if (top) 145f else 265f
                line(listOf(Offset(x,axisY),Offset(x,stemY)), event.third, 3f)
                line((0..24).map { n ->
                    val a=n*2.0*Math.PI/24.0
                    Offset(x+6f*kotlin.math.cos(a).toFloat(),axisY+6f*kotlin.math.sin(a).toFloat())
                },event.third,3f)
                val labelX = (x - 35f).coerceIn(45f,385f)
                label(event.first,labelX,if(top) 105f else 275f,event.third,13f)
                label(event.second,labelX,if(top) 125f else 295f,Color.DarkGray,11f)
            }
            label("भारतीय इतिहास — प्रमुख पड़ाव",105f,35f,blue,20f)
            label("BCE = ईसा पूर्व  |  CE = ईस्वी",125f,365f,Color.DarkGray,12f)
            selectedId = assets.lastOrNull()?.id
            showTimelineDialog = false
        
    }
LaunchedEffect(scriptEventKey, scriptEvent) {
        val event = scriptEvent ?: return@LaunchedEffect
        if (scriptEventKey == 0) return@LaunchedEffect
        if (event.pageCount != null) pageCount = maxOf(pageCount, event.pageCount.coerceIn(1, 500))
        if (event.pageNumber != null) { pageNumber = event.pageNumber.coerceAtLeast(0); pageCount = maxOf(pageCount, pageNumber + 1) }
        val action = event.boardAction.lowercase(Locale.ROOT)
        val inkColor = when (event.colour.lowercase(Locale.ROOT)) {
            "red" -> Color.Red
            "blue" -> Color.Blue
            "green" -> Color(0xFF2E7D32)
            "yellow" -> Color.Yellow
            else -> Color(0xFFD32F2F)
        }
        if (event.boardIndex >= 0) {
            while (boards.size <= event.boardIndex.coerceAtMost(19)) boards.add(mutableStateListOf())
            boardIndex = event.boardIndex.coerceAtMost(19)
            selectedId = null
            selectedIds.clear()
        }
        scriptTargetId = null
        val targetQuery = event.target.trim()
        val targetAsset = if (targetQuery.isBlank()) null else assets.firstOrNull { asset ->
            asset.pageNumber == pageNumber && listOf(asset.caption, asset.id, asset.uri.lastPathSegment.orEmpty())
                .any { label ->
                    label.isNotBlank() && (label.contains(targetQuery, ignoreCase = true) ||
                        targetQuery.contains(label, ignoreCase = true))
                }
        }
        val targetRequiredActions = setOf(
            "delete_target", "delete_asset", "lock_target", "unlock_target", "toggle_lock",
            "copy_target", "copy_asset", "layer_up", "layer_down", "move_target", "set_scale",
            "set_rotation", "set_caption", "crop_reset", "group_target", "ungroup_target",
            "duplicate_target", "duplicate_asset", "rotate_target", "rotate_asset",
            "resize_target", "resize_asset"
        )
        if (action in targetRequiredActions && targetAsset == null) {
            scriptStatus = "Script रुकी: '$targetQuery' target इस page पर नहीं मिला (event $scriptEventKey)।"
            isPlaying = false
            return@LaunchedEffect
        }
        if (action in setOf("paste_target", "paste_asset") && copiedAsset == null) {
            scriptStatus = "Script रुकी: paste के लिए पहले copy_target/copy_asset चलना जरूरी है (event $scriptEventKey)।"
            isPlaying = false
            return@LaunchedEffect
        }
        if (action == "group_target" && (selectedIds + listOfNotNull(targetAsset?.id)).distinct().size < 2) {
            scriptStatus = "Script रुकी: group_target के लिए कम-से-कम 2 selected assets जरूरी हैं (event $scriptEventKey)।"
            isPlaying = false
            return@LaunchedEffect
        }
        if (targetAsset != null) {
            scriptTargetId = targetAsset.id
            selectedId = targetAsset.id
        }
        when (action) {
            "formula", "formula_editor", "insert_formula" -> {
                formulaDraft = event.boardText.ifBlank { event.target }
                if (formulaDraft.isNotBlank()) performScriptFormula()
            }
            "geometry", "geometry_diagram", "insert_geometry" -> {
                geometryChoice = (event.target.ifBlank { event.boardText }).ifBlank { "Triangle (ABC)" }
                val allowed = listOf("Triangle (ABC)", "Right angle (90°)", "Parallel lines", "Angle (∠ABC)", "Circle with radius")
                if (geometryChoice !in allowed) geometryChoice = allowed.firstOrNull { it.equals(geometryChoice, true) || it.contains(geometryChoice, true) } ?: allowed.first()
                performScriptGeometry()
            }
            "graph", "plot_graph", "linear_graph" -> {
                graphSlopeDraft = event.value.ifBlank { "1" }
                graphInterceptDraft = event.value2.ifBlank { "0" }
                if (graphSlopeDraft.toFloatOrNull() != null && graphInterceptDraft.toFloatOrNull() != null) performScriptGraph()
            }
            "science_diagram", "science" -> {
                val options = listOf("Atom", "Plant Cell", "Water Cycle", "Electric Circuit")
                scienceChoice = options.firstOrNull { it.equals(event.target, true) || it.equals(event.boardText, true) } ?: options.first()
                performScriptScience()
            }
            "human_body_diagram", "human_body" -> {
                val options = listOf("Human Body", "Digestive System", "Respiratory System", "Circulatory System", "Skeleton")
                val requested = event.target.ifBlank { event.boardText }
                humanBodyChoice = options.firstOrNull { it.equals(requested, true) || it.contains(requested, true) } ?: options.first()
                performScriptHumanBody()
            }
            "map", "insert_map" -> {
                val requested = event.target.ifBlank { event.boardText }
                mapChoice = if (requested.contains("india", true)) "India Map" else "World Map"
                performScriptMap()
            }
            "history_timeline", "timeline", "insert_timeline" -> performScriptTimeline()
            "select", "select_tool" -> drawTool = "SELECT"
            "pan", "pan_tool" -> drawTool = "PAN"
            "pen", "draw" -> { drawTool = "PEN"; selectedInkColor = inkColor }
            "marker" -> { drawTool = "MARKER"; selectedInkColor = inkColor }
            "highlighter", "highlight_tool" -> { drawTool = "HIGHLIGHTER"; selectedInkColor = inkColor }
            "eraser", "erase_tool" -> drawTool = "ERASER"
            "full_eraser" -> { snapshotInk(); strokes.removeAll { it.pageNumber == pageNumber }; activePoints = emptyList(); drawTool = "SELECT" }
            "line", "dotted_line", "dashed_line", "circle_tool", "rectangle", "triangle", "arrow" ->
                drawTool = action.uppercase(Locale.ROOT)
            "zoom_in" -> boardZoom = (boardZoom * 1.2f).coerceAtMost(3.5f)
            "zoom_out" -> boardZoom = (boardZoom / 1.2f).coerceAtLeast(0.5f)
            "reset_view" -> { boardZoom = 1f; boardPanX = 0f; boardPanY = 0f; drawTool = "SELECT" }
            "set_ink", "ink_settings" -> {
                event.value.toFloatOrNull()?.let { inkWidth = it.coerceIn(1f, 24f) }
                event.value2.toFloatOrNull()?.let { inkAlpha = it.coerceIn(0.1f, 1f) }
                selectedInkColor = inkColor
                inkHex = "#%06X".format(0xFFFFFF and selectedInkColor.toArgb())
            }
            "set_text_style", "text_style" -> {
                event.value.toFloatOrNull()?.let { textSizeSp = it.coerceIn(12f, 56f) }
                event.colour.takeIf { it.isNotBlank() }?.let { value ->
                    textColorArgb = runCatching { android.graphics.Color.parseColor(if (value.startsWith("#")) value else value) }.getOrDefault(textColorArgb)
                }
            }
            "new_board" -> { boards.add(mutableStateListOf()); boardIndex = boards.lastIndex; pageNumber = 0; pageCount = 1; selectedId = null }
            "fullscreen", "enter_fullscreen" -> fullScreen = true
            "exit_fullscreen" -> fullScreen = false
            "next_page" -> { pageNumber++; pageCount = maxOf(pageCount, pageNumber + 1); selectedId = null }
            "previous_page", "prev_page" -> { pageNumber = (pageNumber - 1).coerceAtLeast(0); selectedId = null }
            "insert_page", "new_page" -> {
                snapshot(); snapshotInk()
                assets.indices.filter { assets[it].pageNumber >= pageNumber + 1 }.forEach { idx ->
                    assets[idx] = assets[idx].copy(pageNumber = assets[idx].pageNumber + 1)
                }
                strokes.indices.filter { strokes[it].pageNumber >= pageNumber + 1 }.forEach { idx ->
                    strokes[idx] = strokes[idx].copy(pageNumber = strokes[idx].pageNumber + 1)
                }
                pageNumber++; pageCount = maxOf(pageCount, pageNumber + 1); selectedId = null
            }
            "clear_ink" -> { snapshotInk(); strokes.removeAll { it.pageNumber == pageNumber }; activePoints = emptyList() }
            "undo_ink" -> undoInk()
            "redo_ink" -> redoInk()
            "delete_target", "delete_asset" -> targetAsset?.let { snapshot(); assets.removeAll { asset -> asset.id == it.id }; selectedId = null; selectedIds.remove(it.id); scriptTargetId = null }
            "lock_target", "unlock_target", "toggle_lock" -> targetAsset?.let { target ->
                val index = assets.indexOfFirst { it.id == target.id }
                if (index >= 0) { snapshot(); assets[index] = assets[index].copy(locked = when (action) { "lock_target" -> true; "unlock_target" -> false; else -> !assets[index].locked }) }
            }
            "copy_target", "copy_asset" -> copiedAsset = targetAsset
            "paste_target", "paste_asset" -> copiedAsset?.let { item ->
                snapshot()
                val copy = item.copy(id = java.util.UUID.randomUUID().toString(), x = item.x + 28f, y = item.y + 28f, locked = false, pageNumber = pageNumber, groupId = null)
                assets.add(copy); selectedId = copy.id
            }
            "layer_up" -> targetAsset?.let { target -> val i = assets.indexOfFirst { it.id == target.id }; if (i > 0) { snapshot(); val item = assets.removeAt(i); assets.add(i - 1, item) } }
            "layer_down" -> targetAsset?.let { target -> val i = assets.indexOfFirst { it.id == target.id }; if (i >= 0 && i < assets.lastIndex) { snapshot(); val item = assets.removeAt(i); assets.add(i + 1, item) } }
            "move_target" -> targetAsset?.let { target ->
                val dx = event.value.toFloatOrNull() ?: 0f; val dy = event.value2.toFloatOrNull() ?: 0f
                updateAsset(target.id) { it.copy(x = it.x + dx, y = it.y + dy) }
            }
            "set_scale" -> targetAsset?.let { target -> event.value.toFloatOrNull()?.let { scale -> updateAsset(target.id) { it.copy(scale = scale.coerceIn(.35f, 3f)) } } }
            "set_rotation" -> targetAsset?.let { target -> event.value.toFloatOrNull()?.let { rotation -> updateAsset(target.id) { it.copy(rotation = rotation) } } }
            "set_caption" -> targetAsset?.let { target -> snapshot(); val i = assets.indexOfFirst { it.id == target.id }; if (i >= 0) assets[i] = assets[i].copy(caption = event.boardText) }
            "crop_reset" -> targetAsset?.let { target -> updateAsset(target.id) { it.copy(cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f) } }
            "multi_select_on" -> multiSelect = true
            "multi_select_off" -> { multiSelect = false; selectedIds.clear(); selectedId?.let { selectedIds.add(it) } }
            "group_target" -> targetAsset?.let { target ->
                val ids = (selectedIds + target.id).distinct()
                if (ids.size >= 2) { snapshot(); val group = java.util.UUID.randomUUID().toString(); assets.indices.filter { assets[it].id in ids }.forEach { i -> assets[i] = assets[i].copy(groupId = group) } }
            }
            "ungroup_target" -> targetAsset?.let { target ->
                val group = target.groupId
                if (group != null) { snapshot(); assets.indices.filter { assets[it].groupId == group }.forEach { i -> assets[i] = assets[i].copy(groupId = null) } }
            }
            "undo_asset" -> if (undo.isNotEmpty()) { redo.add(assets.toList()); val old = undo.removeAt(undo.lastIndex); assets.clear(); assets.addAll(old) }
            "redo_asset" -> if (redo.isNotEmpty()) { undo.add(assets.toList()); val next = redo.removeAt(redo.lastIndex); assets.clear(); assets.addAll(next) }
            "delete_page" -> {
                snapshot(); snapshotInk()
                assets.removeAll { it.pageNumber == pageNumber }
                assets.indices.filter { assets[it].pageNumber > pageNumber }.forEach { i -> assets[i] = assets[i].copy(pageNumber = assets[i].pageNumber - 1) }
                val kept = strokes.filter { it.pageNumber != pageNumber }.map { if (it.pageNumber > pageNumber) it.copy(pageNumber = it.pageNumber - 1) else it }
                strokes.clear(); strokes.addAll(kept); pageNumber = (pageNumber - 1).coerceAtLeast(0); selectedId = null
            }
            "duplicate_target", "duplicate_asset" -> targetAsset?.let {
                snapshot()
                val copy = it.copy(id = java.util.UUID.randomUUID().toString(), x = it.x + 24f, y = it.y + 24f, locked = false, groupId = null)
                assets.add(copy); selectedId = copy.id
            }
            "rotate_target", "rotate_asset" -> targetAsset?.let { target -> updateAsset(target.id) { it.copy(rotation = it.rotation + 90f) } }
            "resize_target", "resize_asset" -> targetAsset?.let { target -> updateAsset(target.id) { it.copy(scale = (it.scale * 1.15f).coerceAtMost(3f)) } }
            "stroke", "draw_path" -> {
                snapshotInk()
                val strokeColor = runCatching { Color(android.graphics.Color.parseColor(event.colour.ifBlank { "#D32F2F" })) }.getOrElse { inkColor }
                val fullPath = event.strokePoints
                val drawn = mutableListOf<Offset>()
                val started = android.os.SystemClock.elapsedRealtime()
                fullPath.forEachIndexed { pointIndex, point ->
                    drawn.add(point)
                    val targetElapsed = (event.strokeDurationMs * (pointIndex + 1) / fullPath.size)
                    val wait = targetElapsed - (android.os.SystemClock.elapsedRealtime() - started)
                    if (wait > 0L) delay(wait)
                    val liveStroke = BoardStroke(drawn.toList(), strokeColor, event.value.toFloatOrNull()?.coerceIn(1f, 18f) ?: 4f, pageNumber)
                    val previous = strokes.lastOrNull()
                    if (previous != null && previous.pageNumber == pageNumber && previous.color == strokeColor && previous.points == drawn.dropLast(1)) strokes[strokes.lastIndex] = liveStroke
                    else strokes.add(liveStroke)
                }
            }
            "write", "write_text", "text", "type" -> if (event.boardText.isNotBlank()) {
                snapshot()
                val x = if (event.boardLayout.equals("right", true)) 250f else 35f
                assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), Uri.EMPTY, BoardAssetKind.TEXT,
                    x=x, y=45f, caption=event.boardText, pageNumber=pageNumber,
                    textSizeSp=24f, textColorArgb=android.graphics.Color.BLACK,
                    textBackgroundArgb=android.graphics.Color.TRANSPARENT, revealText=true))
                selectedId = assets.last().id
            }
            "circle", "highlight" -> {
                snapshotInk()
                val density = context.resources.displayMetrics.density
                val target = targetAsset
                val cx = if (target != null) target.x + (if (target.kind == BoardAssetKind.VIDEO) 110f else 120f) * density
                    else if (event.boardLayout.equals("right", true)) 330f else 190f
                val cy = if (target != null) target.y + (if (target.kind == BoardAssetKind.VIDEO) 70f else 90f) * density else 180f
                val radius = if (target != null) (if (target.kind == BoardAssetKind.VIDEO) 125f else 140f) * density else 75f
                val points = (0..80).map { n ->
                    val angle = n * 2.0 * Math.PI / 80.0
                    Offset(cx + radius * kotlin.math.cos(angle).toFloat(), cy + radius * kotlin.math.sin(angle).toFloat())
                }
                strokes.add(BoardStroke(points, inkColor, 5f, pageNumber))
            }
            "underline" -> {
                snapshotInk()
                strokes.add(BoardStroke(listOf(Offset(55f, 230f), Offset(390f, 230f)), inkColor, 5f, pageNumber))
            }
            "erase", "clear" -> {
                snapshotInk()
                if (action == "clear") strokes.removeAll { it.pageNumber == pageNumber }
                else {
                    val center = Offset(220f, 180f)
                    val old = strokes.toList()
                    strokes.clear()
                    old.forEach { stroke -> strokes.addAll(eraseStrokeAt(stroke, center, 90f)) }
                }
            }
        }
        if (event.mediaUri.isNotBlank()) {
            runCatching {
                val uri = Uri.parse(event.mediaUri)
                if (uri.scheme == "content" || uri.scheme == "file") {
                    snapshot()
                    assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), uri, BoardAssetKind.IMAGE,
                        x = if (event.boardLayout.equals("right", true)) 250f else 25f,
                        y = 65f, scale = 1f, caption = event.media, pageNumber = pageNumber))
                }
            }
        }
    }

    var mediaImportStatus by remember { mutableStateOf("") }
    val importMedia = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        var imported = 0
        val failures = mutableListOf<String>()
        uris.forEachIndexed { index, uri ->
            runCatching {
                runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                val mime = context.contentResolver.getType(uri).orEmpty()
                when {
                    mime.startsWith("image/") -> addAsset(uri, BoardAssetKind.IMAGE)
                    mime.startsWith("video/") -> addAsset(uri, BoardAssetKind.VIDEO)
                    mime == "application/pdf" -> addAsset(uri, BoardAssetKind.PDF_PAGE)
                    else -> error("Unsupported media type: ${mime.ifBlank { "unknown" }}")
                }
                imported++
            }.onFailure { failures.add("${index + 1}: ${it.message ?: it.javaClass.simpleName}") }
        }
        mediaImportStatus = if (failures.isEmpty()) "$imported media board पर जोड़ी गईं।" else
            "$imported media जोड़ी गईं; ${failures.size} में error: ${failures.take(3).joinToString(" | ")}"
    }

    LaunchedEffect(Unit) {
        val file = File(context.filesDir, "board_state.json")
        runCatching {
            if (file.exists()) {
                val root = JSONObject(file.readText())
                val savedBoards = root.optJSONArray("boards") ?: JSONArray()
                boards.clear()
                for (bi in 0 until savedBoards.length()) {
                    val arr = savedBoards.optJSONArray(bi) ?: JSONArray()
                    val board = mutableStateListOf<BoardAsset>()
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        board.add(BoardAsset(
                            id = java.util.UUID.randomUUID().toString(), uri = Uri.parse(item.optString("uri")),
                            kind = BoardAssetKind.valueOf(item.optString("kind", "IMAGE")),
                            pdfPage = item.optInt("page"), x = item.optDouble("x").toFloat(), y = item.optDouble("y").toFloat(),
                            scale = item.optDouble("scale", 1.0).toFloat(), rotation = item.optDouble("rotation").toFloat(),
                            locked = item.optBoolean("locked"), caption = item.optString("caption"),
                            cropped = item.optBoolean("cropped"), cropLeft = item.optDouble("cropLeft", 0.0).toFloat(),
                            cropTop = item.optDouble("cropTop", 0.0).toFloat(), cropRight = item.optDouble("cropRight", 1.0).toFloat(),
                            cropBottom = item.optDouble("cropBottom", 1.0).toFloat(), pageNumber = item.optInt("pageNumber"), groupId = item.optString("groupId").takeIf { it.isNotBlank() }, textSizeSp = item.optDouble("textSizeSp", 22.0).toFloat(), textColorArgb = item.optInt("textColorArgb", android.graphics.Color.BLACK), textBackgroundArgb = item.optInt("textBackgroundArgb", android.graphics.Color.WHITE)
                        ))
                    }
                    boards.add(board)
                }
                if (boards.isEmpty()) boards.add(mutableStateListOf())
                // Rebuild PDF page bitmaps from the app-private copies saved in board assets.
                boards.flatMap { it.toList() }
                    .filter { it.kind == BoardAssetKind.PDF_PAGE }
                    .map { it.uri }
                    .distinctBy { it.toString() }
                    .forEach { pdfUri ->
                        // PDF pages are rendered on demand by BoardAssetView to keep memory bounded.
                    }
                boardIndex = root.optInt("active", 0).coerceIn(0, boards.lastIndex)
                pageNumber = root.optInt("activePage", 0).coerceAtLeast(0)
                val savedInk = root.optJSONArray("ink") ?: JSONArray()
                for (si in 0 until savedInk.length()) {
                    val strokeJson = savedInk.getJSONObject(si)
                    val pts = strokeJson.optJSONArray("points") ?: JSONArray()
                    val points = (0 until pts.length()).map { pi -> val p = pts.getJSONObject(pi); Offset(p.optDouble("x").toFloat(), p.optDouble("y").toFloat()) }
                    if (points.size > 1) strokes.add(BoardStroke(points, Color(strokeJson.optInt("color", android.graphics.Color.BLACK)), strokeJson.optDouble("width", 4.0).toFloat(), strokeJson.optInt("pageNumber", 0)))
                }
            }
        }
        restored = true
    }

    LaunchedEffect(boards, boardIndex, restored) {
        if (!restored) return@LaunchedEffect
        snapshotFlow { Pair(Triple(boards.map { it.toList() }, boardIndex, strokes.toList()), pageNumber) }.collect { (state, activePage) ->
            val (boardSnapshots, activeBoard, inkSnapshots) = state
            delay(350)
            val root = JSONObject()
            val boardArray = JSONArray()
            boardSnapshots.forEach { board ->
                val arr = JSONArray()
                board.forEach { item ->
                    arr.put(JSONObject().put("uri", item.uri.toString()).put("kind", item.kind.name)
                        .put("page", item.pdfPage).put("x", item.x).put("y", item.y)
                        .put("scale", item.scale).put("rotation", item.rotation)
                        .put("locked", item.locked).put("caption", item.caption)
                        .put("cropped", item.cropped).put("cropLeft", item.cropLeft).put("cropTop", item.cropTop)
                        .put("cropRight", item.cropRight).put("cropBottom", item.cropBottom).put("pageNumber", item.pageNumber).put("groupId", item.groupId ?: "").put("textSizeSp", item.textSizeSp).put("textColorArgb", item.textColorArgb).put("textBackgroundArgb", item.textBackgroundArgb))
                }
                boardArray.put(arr)
            }
            val inkArray = JSONArray()
            inkSnapshots.forEach { stroke ->
                val points = JSONArray()
                stroke.points.forEach { point -> points.put(JSONObject().put("x", point.x).put("y", point.y)) }
                inkArray.put(JSONObject().put("points", points).put("color", stroke.color.toArgb()).put("width", stroke.width).put("pageNumber", stroke.pageNumber))
            }
            root.put("boards", boardArray).put("active", activeBoard).put("activePage", activePage).put("ink", inkArray)
            runCatching { File(context.filesDir, "board_state.json").writeText(root.toString()) }
        }
    }
    Column(modifier.fillMaxWidth().wrapContentHeight().background(Color(0xFF20252B)).padding(8.dp)) {
        if (!fullScreen) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { pageNumber = (pageNumber - 1).coerceAtLeast(0); selectedId = null }, enabled = pageNumber > 0) { Text("Previous Page") }
                Text("Page " + (pageNumber + 1), color = Color.White)
                TextButton(onClick = { pageNumber++; selectedId = null }) { Text("Next Page") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { importMedia.launch(arrayOf("image/*", "video/*", "application/pdf")) }, modifier = Modifier.weight(1f)) { Text("Photo / PDF / Video Import") }
            }
            val selectedBoardMedia = assets.firstOrNull { it.id == selectedId && it.kind != BoardAssetKind.TEXT }
            if (selectedBoardMedia != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        val idx = assets.indexOfFirst { it.id == selectedBoardMedia.id }
                        if (idx >= 0) { snapshot(); assets[idx] = assets[idx].copy(scale = 1f, x = 0f, y = 0f, rotation = 0f) }
                    }, modifier = Modifier.weight(1f)) { Text("Fit to 16:9 Board") }
                    OutlinedButton(onClick = {
                        val idx = assets.indexOfFirst { it.id == selectedBoardMedia.id }
                        if (idx >= 0) { snapshot(); assets[idx] = assets[idx].copy(scale = (assets[idx].scale * 1.2f).coerceAtMost(5f)) }
                    }, modifier = Modifier.weight(1f)) { Text("Zoom +") }
                    OutlinedButton(onClick = {
                        val idx = assets.indexOfFirst { it.id == selectedBoardMedia.id }
                        if (idx >= 0) { snapshot(); assets[idx] = assets[idx].copy(scale = (assets[idx].scale / 1.2f).coerceAtLeast(0.25f)) }
                    }, modifier = Modifier.weight(1f)) { Text("Zoom −") }
                }
                Text("Image/PDF को बोर्ड के अंदर pinch से zoom और drag से move करें।", color = Color(0xFFB7D9FF), style = MaterialTheme.typography.bodySmall)
            }
            if (mediaImportStatus.isNotBlank()) Text(mediaImportStatus, color = Color(0xFFB7D9FF), style = MaterialTheme.typography.bodySmall)
            }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!fullScreen) {
                LazyColumn(
                    modifier = Modifier.width(76.dp).heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        TextButton(onClick = {
                            snapshot(); snapshotInk()
                            assets.indices.filter { assets[it].pageNumber >= pageNumber }.forEach { i -> assets[i] = assets[i].copy(pageNumber = assets[i].pageNumber + 1) }
                            strokes.indices.filter { strokes[it].pageNumber >= pageNumber }.forEach { i -> strokes[i] = strokes[i].copy(pageNumber = strokes[i].pageNumber + 1) }
                            pageNumber++; pageCount = maxOf(pageCount + 1, pageNumber + 1); selectedId = null
                        }, modifier = Modifier.fillMaxWidth()) { Text("+ Page", color = Color.White, fontSize = 11.sp) }
                    }
                    items(thumbnailPageCount) { pageIndex ->
                        val isActivePage = pageNumber == pageIndex
                        val pageItemCount = assets.count { it.pageNumber == pageIndex }
                        val pageInkCount = strokes.count { it.pageNumber == pageIndex }
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp))
                                .background(if (isActivePage) Color(0xFF164B78) else Color(0xFF303943))
                                .border(if (isActivePage) 2.dp else 1.dp, if (isActivePage) Color(0xFF42B6FF) else Color(0xFF66717D), RoundedCornerShape(7.dp))
                                .clickable { pageNumber = pageIndex; selectedId = null }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(3.dp)).background(Color(0xFFFDFDFD))) {
                                Canvas(Modifier.fillMaxSize()) {
                                    strokes.filter { it.pageNumber == pageIndex }.forEach { stroke ->
                                        if (stroke.points.size > 1) {
                                            val path = Path().apply {
                                                moveTo(stroke.points.first().x * size.width / 500f, stroke.points.first().y * size.height / 400f)
                                                stroke.points.drop(1).forEach { lineTo(it.x * size.width / 500f, it.y * size.height / 400f) }
                                            }
                                            drawPath(path, stroke.color, style = Stroke(width = (stroke.width * size.width / 500f).coerceAtLeast(.5f)))
                                        }
                                    }
                                }
                                assets.filter { it.pageNumber == pageIndex }.take(5).forEach { item ->
                                    val miniModifier = Modifier.offset(x = (item.x * 0.12f).dp, y = (item.y * 0.12f).dp)
                                        .size(width = 24.dp, height = 15.dp)
                                    when (item.kind) {
                                        BoardAssetKind.IMAGE -> AsyncImage(item.uri, item.caption, miniModifier, contentScale = ContentScale.Crop)
                                        BoardAssetKind.PDF_PAGE -> BoardAssetView(item, pdfBitmaps, miniModifier)
                                        BoardAssetKind.TEXT -> Text(item.caption.take(22), modifier = miniModifier, color = Color(item.textColorArgb), fontSize = 4.sp, maxLines = 2)
                                        BoardAssetKind.VIDEO -> Box(miniModifier.background(Color.DarkGray), contentAlignment = Alignment.Center) { Text("▶", color = Color.White, fontSize = 7.sp) }
                                    }
                                }
                                if (pageItemCount == 0 && pageInkCount == 0) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Blank", color = Color.LightGray, fontSize = 7.sp) }
                                }
                            }
                            Text("Page ${pageIndex + 1}", color = Color.White, fontSize = 10.sp, maxLines = 1)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                TextButton(enabled = pageIndex > 0, onClick = {
                                    val swap = pageIndex - 1
                                    assets.indices.forEach { i -> if (assets[i].pageNumber == pageIndex) assets[i] = assets[i].copy(pageNumber = swap) else if (assets[i].pageNumber == swap) assets[i] = assets[i].copy(pageNumber = pageIndex) }
                                    strokes.indices.forEach { i -> if (strokes[i].pageNumber == pageIndex) strokes[i] = strokes[i].copy(pageNumber = swap) else if (strokes[i].pageNumber == swap) strokes[i] = strokes[i].copy(pageNumber = pageIndex) }
                                    if (pageNumber == pageIndex) pageNumber = swap else if (pageNumber == swap) pageNumber = pageIndex
                                }) { Text("↑", color = Color.White, fontSize = 10.sp) }
                                TextButton(enabled = pageIndex < thumbnailPageCount - 1, onClick = {
                                    val swap = pageIndex + 1
                                    assets.indices.forEach { i -> if (assets[i].pageNumber == pageIndex) assets[i] = assets[i].copy(pageNumber = swap) else if (assets[i].pageNumber == swap) assets[i] = assets[i].copy(pageNumber = pageIndex) }
                                    strokes.indices.forEach { i -> if (strokes[i].pageNumber == pageIndex) strokes[i] = strokes[i].copy(pageNumber = swap) else if (strokes[i].pageNumber == swap) strokes[i] = strokes[i].copy(pageNumber = pageIndex) }
                                    if (pageNumber == pageIndex) pageNumber = swap else if (pageNumber == swap) pageNumber = pageIndex
                                }) { Text("↓", color = Color.White, fontSize = 10.sp) }
                            }
                        }
                    }
                }
            }
            // Keep all pan/zoom content clipped to the 16:9 board viewport.
            // Gestures must never move or scale the surrounding app controls.
            Box(Modifier.weight(1f).aspectRatio(16f / 9f).clipToBounds().onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                onBoardBoundsChanged(android.graphics.Rect(bounds.left.toInt(), bounds.top.toInt(), bounds.right.toInt(), bounds.bottom.toInt()))
            }) {
            Box(Modifier.fillMaxSize().background(Color(0xFFFDFDFD))
                .pointerInput(drawTool) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (drawTool == "PAN") {
                            if (zoom != 1f) boardZoom = (boardZoom * zoom).coerceIn(0.5f, 3.5f)
                            boardPanX += pan.x
                            boardPanY += pan.y
                        }
                    }
                }
                .graphicsLayer {
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                    scaleX = boardZoom
                    scaleY = boardZoom
                    translationX = boardPanX
                    translationY = boardPanY
                }) {
            pageAssets.forEach { asset ->
                val isSelected = selectedId == asset.id
                val w = if (asset.kind == BoardAssetKind.VIDEO) 220.dp else 240.dp
                val h = if (asset.kind == BoardAssetKind.VIDEO) 140.dp else 180.dp
                val isBoardMedia = asset.kind != BoardAssetKind.TEXT
                Box(
                    (if (isBoardMedia) Modifier.fillMaxSize() else Modifier.offset { IntOffset(asset.x.roundToInt(), asset.y.roundToInt()) }.size(w * asset.scale, h * asset.scale))
                        .graphicsLayer {
                            rotationZ = asset.rotation
                            if (isBoardMedia) {
                                scaleX = asset.scale
                                scaleY = asset.scale
                                translationX = asset.x
                                translationY = asset.y
                            }
                        }
                        .then(
                            if (isBoardMedia) Modifier.pointerInput(asset.id, asset.locked, asset.scale) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    if (!asset.locked) {
                                        val idx = assets.indexOfFirst { it.id == asset.id }
                                        if (idx >= 0) {
                                            val current = assets[idx]
                                            assets[idx] = current.copy(
                                                scale = (current.scale * zoom).coerceIn(0.25f, 5f),
                                                x = current.x + pan.x,
                                                y = current.y + pan.y
                                            )
                                        }
                                    }
                                }
                            } else Modifier
                        )
                        .then(if (isSelected) Modifier.border(2.dp, Color(0xFF1976D2)) else Modifier)
                        .pointerInput(asset.id, asset.locked) {
                            detectDragGestures(
                                onDragStart = { if (!asset.locked) snapshot() },
                                onDrag = { change, drag ->
                                    change.consume()
                                    if (!asset.locked) {
                                        val dx = drag.x
                                        val dy = drag.y
                                        val group = asset.groupId
                                        if (group != null) {
                                            assets.indices.filter { assets[it].groupId == group }.forEach { idx ->
                                                assets[idx] = assets[idx].copy(x = assets[idx].x + dx, y = assets[idx].y + dy)
                                            }
                                        } else {
                                            val idx = assets.indexOfFirst { it.id == asset.id }
                                            if (idx >= 0) assets[idx] = assets[idx].copy(x = assets[idx].x + dx, y = assets[idx].y + dy)
                                        }
                                    }
                                }
                            )
                        }
                        .clickable {
                            selectedId = asset.id
                            if (multiSelect) {
                                if (selectedIds.contains(asset.id)) selectedIds.remove(asset.id) else selectedIds.add(asset.id)
                            } else {
                                selectedIds.clear(); selectedIds.add(asset.id)
                            }
                        }
                ) {
                    BoardAssetView(asset, pdfBitmaps, Modifier.fillMaxSize())
                    if (asset.caption.isNotBlank() && asset.caption != "IMAGE" && asset.caption != "VIDEO" && !asset.caption.startsWith("PDF page ")) { Text(asset.caption, Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0xAAFFFFFF)).padding(5.dp), color = Color.Black) }
                    if (isSelected) Text("Selected", Modifier.align(Alignment.TopStart).background(Color(0xAA1976D2)).padding(3.dp), color = Color.White, fontSize = 10.sp)
                }
            }
            if (assets.isEmpty()) Text("यहाँ Image, Video या PDF जोड़ें", Modifier.align(Alignment.Center), color = Color.DarkGray)
            Canvas(Modifier.fillMaxSize().then(if (drawTool == "SELECT" || drawTool == "PAN") Modifier else Modifier.pointerInput(drawTool) {
                detectDragGestures(
                    onDragStart = { start ->
                        when (drawTool) {
                            "PEN", "MARKER", "HIGHLIGHTER" -> { snapshotInk(); activePoints = listOf(start) }
                            "ERASER" -> snapshotInk()
                            "LINE", "DOTTED LINE", "UNDERLINE", "RECTANGLE", "CIRCLE", "TRIANGLE", "ARROW" -> { snapshotInk(); shapeStart = start; shapeEnd = start }
                        }
                    },
                    onDrag = { change, _ ->
                        val p = change.position
                        if (drawTool in listOf("PEN", "MARKER", "HIGHLIGHTER")) activePoints = activePoints + p
                        else if (drawTool in listOf("LINE", "DOTTED LINE", "UNDERLINE", "RECTANGLE", "CIRCLE", "TRIANGLE", "ARROW")) shapeEnd = p
                        else if (drawTool == "ERASER") {
                            val updated = strokes.flatMap { stroke ->
                                if (stroke.pageNumber == pageNumber) eraseStrokeAt(stroke, p, 24f) else listOf(stroke)
                            }
                            strokes.clear()
                            strokes.addAll(updated)
                        }
                        change.consume()
                    },
                    onDragEnd = {
                        if (drawTool in listOf("PEN", "MARKER", "HIGHLIGHTER") && activePoints.size > 1) {
                            val factor = if (drawTool == "MARKER") 2f else if (drawTool == "HIGHLIGHTER") 3f else 1f
                            val alpha = if (drawTool == "HIGHLIGHTER") minOf(inkAlpha, 0.28f) else inkAlpha
                            strokes.add(BoardStroke(activePoints, selectedInkColor.copy(alpha = alpha), inkWidth * factor, pageNumber))
                        }
                        val start = shapeStart
                        if (start != null && drawTool in listOf("LINE", "DOTTED LINE", "UNDERLINE", "RECTANGLE", "CIRCLE", "TRIANGLE", "ARROW")) {
                            val end = shapeEnd ?: start
                            val left = minOf(start.x, end.x); val right = maxOf(start.x, end.x)
                            val top = minOf(start.y, end.y); val bottom = maxOf(start.y, end.y)
                            val pts = when (drawTool) {
                                "LINE", "UNDERLINE" -> listOf(start, end)
                                "DOTTED LINE" -> {
                                    val dx = end.x - start.x
                                    val dy = end.y - start.y
                                    val distance = kotlin.math.sqrt(dx*dx + dy*dy)
                                    val steps = (distance / 8f).toInt().coerceAtLeast(1)
                                    (0..steps).filter { it % 2 == 0 }.map { n ->
                                        Offset(start.x + dx*n/steps, start.y + dy*n/steps)
                                    }
                                }
                                "RECTANGLE" -> listOf(Offset(left,top),Offset(right,top),Offset(right,bottom),Offset(left,bottom),Offset(left,top))
                                "TRIANGLE" -> listOf(Offset((left+right)/2,top),Offset(right,bottom),Offset(left,bottom),Offset((left+right)/2,top))
                                "CIRCLE" -> (0..72).map { n -> val a=n*2.0*Math.PI/72.0; Offset((left+right)/2f+((right-left)/2f*kotlin.math.cos(a)).toFloat(),(top+bottom)/2f+((bottom-top)/2f*kotlin.math.sin(a)).toFloat()) }
                                else -> listOf(start,end,Offset(end.x-18f,end.y-8f),end,Offset(end.x-8f,end.y-18f))
                            }
                            if (pts.size > 1) strokes.add(BoardStroke(pts, selectedInkColor.copy(alpha=inkAlpha), inkWidth, pageNumber))
                        }
                        shapeStart = null; shapeEnd = null; activePoints = emptyList()
                    }
                )
            })) {
                (strokes.filter { it.pageNumber == pageNumber } + listOfNotNull(if (activePoints.size > 1) {
                    val factor = if (drawTool == "MARKER") 2f else if (drawTool == "HIGHLIGHTER") 3f else 1f
                    val alpha = if (drawTool == "HIGHLIGHTER") minOf(inkAlpha, 0.28f) else inkAlpha
                    BoardStroke(activePoints, selectedInkColor.copy(alpha = alpha), inkWidth * factor, pageNumber)
                } else null)).forEach { stroke ->
                    val path = Path().apply { moveTo(stroke.points.first().x, stroke.points.first().y); stroke.points.drop(1).forEach { lineTo(it.x, it.y) } }
                    drawPath(path, stroke.color, style = Stroke(width = stroke.width))
                }
            }
            }
            TeacherOverlay(
                visible = teacherVisible,
                teacherPoint = teacherPoint,
                teacherExpression = teacherExpression,
                teacherAction = teacherAction,
                teacherTalking = teacherTalking
            )
            }
        }
        if (!fullScreen) {
            Text("Page " + (pageNumber + 1) + " • Items: " + pageAssets.size + " • Board " + (boardIndex + 1), color = Color.White)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF071426)).border(1.dp, Color(0xFF168BFF), RoundedCornerShape(14.dp)).padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(onClick = { pageNumber = (pageNumber - 1).coerceAtLeast(0); selectedId = null }, enabled = pageNumber > 0, modifier = Modifier.weight(1f)) { Text("‹ Previous") }
                TextButton(onClick = { pageNumber++; selectedId = null }, modifier = Modifier.weight(1f)) { Text("Next ›") }
                TextButton(onClick = { snapshot(); snapshotInk(); assets.clear(); strokes.removeAll { it.pageNumber == pageNumber }; selectedId = null }, modifier = Modifier.weight(1f)) { Text("Clear Board") }
                TextButton(onClick = { if (undo.isNotEmpty()) { redo.add(assets.toList()); val old = undo.removeAt(undo.lastIndex); assets.clear(); assets.addAll(old) } else undoInk() }, modifier = Modifier.weight(1f)) { Text("Undo") }
                TextButton(onClick = { if (redo.isNotEmpty()) { undo.add(assets.toList()); val next = redo.removeAt(redo.lastIndex); assets.clear(); assets.addAll(next) } else redoInk() }, modifier = Modifier.weight(1f)) { Text("Redo") }
            }
            if (cropMode && selectedId != null) {
                val cropIndex = assets.indexOfFirst { it.id == selectedId }
                if (cropIndex >= 0 && assets[cropIndex].kind == BoardAssetKind.IMAGE) {
                    val item = assets[cropIndex]
                    Column(Modifier.fillMaxWidth().background(Color(0xFF303842)).padding(8.dp)) {
                        Text("Crop area — adjust edges", color = Color.White)
                        Text("Left", color = Color.White)
                        Slider(item.cropLeft, { v -> updateAsset(item.id) { it.copy(cropLeft=v.coerceAtMost(item.cropRight-0.05f)) } }, valueRange=0f..0.9f)
                        Text("Top", color = Color.White)
                        Slider(item.cropTop, { v -> updateAsset(item.id) { it.copy(cropTop=v.coerceAtMost(item.cropBottom-0.05f)) } }, valueRange=0f..0.9f)
                        Text("Right", color = Color.White)
                        Slider(item.cropRight, { v -> updateAsset(item.id) { it.copy(cropRight=v.coerceAtLeast(item.cropLeft+0.05f)) } }, valueRange=0.1f..1f)
                        Text("Bottom", color = Color.White)
                        Slider(item.cropBottom, { v -> updateAsset(item.id) { it.copy(cropBottom=v.coerceAtLeast(item.cropTop+0.05f)) } }, valueRange=0.1f..1f)
                    }
                }
            }
            if (selectedId != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { cropMode = !cropMode }, enabled = selectedId != null) { Text(if (cropMode) "Close Crop" else "Crop Image") }
                    TextButton(onClick = { selectedId?.let { id -> updateAsset(id) { it.copy(cropLeft=0f,cropTop=0f,cropRight=1f,cropBottom=1f) } } }, enabled = selectedId != null) { Text("Reset Crop") }
                    Text("Selected item: ${assets.indexOfFirst { it.id == selectedId } + 1}", color = Color.White)
                }
            }
        }
    }
    if (showTimelineDialog) AlertDialog(
        onDismissRequest = { showTimelineDialog = false },
        title = { Text("Indian History Timeline") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("प्रमुख ऐतिहासिक कालक्रम बोर्ड पर timeline के रूप में जुड़ेगा।")
                Text("सभी तिथियाँ अनुमानित/प्रचलित ऐतिहासिक काल-सीमाएँ हैं।", style = MaterialTheme.typography.bodySmall)
                Text("सिंधु सभ्यता → वैदिक काल → मौर्य → गुप्त → दिल्ली सल्तनत → मुगल → 1857 → 1947", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { performScriptTimeline() }) { Text("Insert Timeline") } },
        dismissButton = { TextButton(onClick = { showTimelineDialog = false }) { Text("Cancel") } }
    )

    if (showMapDialog) AlertDialog(
        onDismissRequest = { showMapDialog = false },
        title = { Text("World Map & India Map") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("World Map", "India Map").forEach { option ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = mapChoice == option, onClick = { mapChoice = option })
                        Text(option)
                    }
                }
                Text("यह शिक्षण के लिए simplified schematic है; scale या exact political boundaries के लिए नहीं।", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { performScriptMap() }) { Text("Insert Map") } },
        dismissButton = { TextButton(onClick = { showMapDialog = false }) { Text("Cancel") } }
    )

    if (showHumanBodyDialog) AlertDialog(
        onDismissRequest = { showHumanBodyDialog = false },
        title = { Text("Human Body Diagrams") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("Human Body", "Digestive System", "Respiratory System", "Circulatory System", "Skeleton").forEach { option ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = humanBodyChoice == option, onClick = { humanBodyChoice = option })
                        Text(option)
                    }
                }
                Text("शैक्षिक schematic diagram current board page पर labels सहित बनेगा।", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { performScriptHumanBody() }) { Text("Insert Diagram") } },
        dismissButton = { TextButton(onClick = { showHumanBodyDialog = false }) { Text("Cancel") } }
    )

    if (showScienceDialog) AlertDialog(
        onDismissRequest = { showScienceDialog = false },
        title = { Text("Science Diagram Library") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("Atom", "Plant Cell", "Water Cycle", "Electric Circuit").forEach { option ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = scienceChoice == option, onClick = { scienceChoice = option })
                        Text(option)
                    }
                }
                Text("Diagram current board page पर editable ink और labels के रूप में जुड़ेगा।", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { performScriptScience() }) { Text("Insert Diagram") } },
        dismissButton = { TextButton(onClick = { showScienceDialog = false }) { Text("Cancel") } }
    )

    if (showGraphDialog) AlertDialog(
        onDismissRequest = { showGraphDialog = false },
        title = { Text("Linear Graph Plotter") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("y = mx + c  (x और y की सीमा −10 से +10)")
                OutlinedTextField(value = graphSlopeDraft, onValueChange = { graphSlopeDraft = it }, label = { Text("Slope (m)") }, singleLine = true)
                OutlinedTextField(value = graphInterceptDraft, onValueChange = { graphInterceptDraft = it }, label = { Text("Intercept (c)") }, singleLine = true)
                Text("उदाहरण: m = 2 और c = 1 से y = 2x + 1 का graph बनेगा।", style = MaterialTheme.typography.bodySmall)
                if (graphSlopeDraft.toFloatOrNull() == null || graphInterceptDraft.toFloatOrNull() == null) {
                    Text("m और c में valid number लिखें।", color = Color.Red)
                }
            }
        },
        confirmButton = { TextButton(
            enabled = graphSlopeDraft.toFloatOrNull() != null && graphInterceptDraft.toFloatOrNull() != null,
            onClick = { performScriptGraph() }
        ) { Text("Plot on Board") } },
        dismissButton = { TextButton(onClick = { showGraphDialog = false }) { Text("Cancel") } }
    )

    if (showGeometryDialog) AlertDialog(
        onDismissRequest = { showGeometryDialog = false },
        title = { Text("Geometry Tools") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Triangle (ABC)", "Right angle (90°)", "Parallel lines", "Angle (∠ABC)", "Circle with radius").forEach { option ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = geometryChoice == option, onClick = { geometryChoice = option })
                        Text(option)
                    }
                }
                Text("चुना हुआ diagram current board page पर बनेगा।", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { performScriptGeometry() }) { Text("Insert Diagram") } },
        dismissButton = { TextButton(onClick = { showGeometryDialog = false }) { Text("Cancel") } }
    )

    if (showFormulaDialog) AlertDialog(
        onDismissRequest = { showFormulaDialog = false },
        title = { Text("Formula Editor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = formulaDraft, onValueChange = { formulaDraft = it }, label = { Text("Equation / formula") }, minLines = 2)
                Text("Quick insert")
                val symbols = listOf("²", "³", "√", "π", "θ", "÷", "×", "±", "≤", "≥", "≠", "∠", "°", "∞", "∑", "Δ", "→", "∝")
                symbols.chunked(6).forEach { rowSymbols ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rowSymbols.forEach { symbol ->
                            OutlinedButton(onClick = { formulaDraft += symbol }, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)) { Text(symbol) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { formulaDraft += " = " }) { Text("= equals") }
                    OutlinedButton(onClick = { formulaDraft += " / " }) { Text("Fraction /") }
                    OutlinedButton(onClick = { formulaDraft += " ( )" }) { Text("Brackets") }
                }
                Text("Formula board पर editable text item की तरह जुड़ेगा।", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { performScriptFormula() }) { Text("Insert on Board") } },
        dismissButton = { TextButton(onClick = { showFormulaDialog = false }) { Text("Cancel") } }
    )

    if (showTextDialog) AlertDialog(
        onDismissRequest = { showTextDialog=false },
        title = { Text("Board text") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(textDraft, { textDraft=it }, label={ Text("Text") }, minLines=3)
                Text("Font size: ${textSizeSp.toInt()} sp")
                Slider(value=textSizeSp, onValueChange={ textSizeSp=it }, valueRange=12f..56f)
                Text("Text colour")
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf(android.graphics.Color.BLACK, android.graphics.Color.RED, android.graphics.Color.BLUE, android.graphics.Color.rgb(0,128,0), android.graphics.Color.rgb(255,140,0), android.graphics.Color.WHITE).forEach { value ->
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(5.dp)).background(Color(value)).border(1.dp, Color.Gray, RoundedCornerShape(5.dp)).clickable { textColorArgb=value })
                    }
                }
                Text("Text background")
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf(android.graphics.Color.WHITE, android.graphics.Color.YELLOW, android.graphics.Color.LTGRAY, android.graphics.Color.TRANSPARENT).forEach { value ->
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(5.dp)).background(Color(value)).border(1.dp, Color.Gray, RoundedCornerShape(5.dp)).clickable { textBackgroundArgb=value })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = {
            if (textDraft.isNotBlank()) {
                val id = selectedId
                val index = assets.indexOfFirst { it.id == id }
                if (index >= 0 && assets[index].kind != BoardAssetKind.TEXT) {
                    snapshot(); assets[index] = assets[index].copy(caption = textDraft, textSizeSp = textSizeSp, textColorArgb = textColorArgb, textBackgroundArgb = textBackgroundArgb)
                } else {
                    snapshot()
                    assets.add(BoardAsset(java.util.UUID.randomUUID().toString(), Uri.EMPTY, BoardAssetKind.TEXT, x = 40f, y = 40f, caption = textDraft, pageNumber = pageNumber, textSizeSp = textSizeSp, textColorArgb = textColorArgb, textBackgroundArgb = textBackgroundArgb))
                    selectedId = assets.last().id
                }
            }
            textDraft=""; showTextDialog=false
        }) { Text("Save") } },
        dismissButton = { TextButton(onClick={showTextDialog=false}) { Text("Cancel") } }
    )
}

@Composable
private fun TeacherOverlay(
    visible: Boolean,
    teacherPoint: String,
    teacherExpression: String,
    teacherAction: String?,
    teacherTalking: Boolean
) {
    // Entry glow is temporary: it switches off after the entrance and never remains lit.
    var glowActive by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            glowActive = true
            delay(700)
            glowActive = false
        } else {
            glowActive = false
        }
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(0.42f).fillMaxHeight(0.72f),
            // Position and bounds remain identical before and after entry; only opacity changes.
            enter = fadeIn(animationSpec = tween(420)),
            exit = fadeOut(animationSpec = tween(220))
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                if (glowActive) {
                    Box(Modifier.fillMaxSize(0.92f).background(Brush.radialGradient(colors = listOf(Color(0xAA38BDF8), Color(0x553B82F6), Color.Transparent))))
                }
                TeacherModelPreview(
                    teacherPoint,
                    teacherExpression,
                    teacherAction,
                    teacherTalking,
                    speechViseme,
                    Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.98f)
                )
            }
        }
    }
}


@Composable
private fun TeacherStudio() {
    val context = LocalContext.current
    var boardCaptureBounds by remember { mutableStateOf<android.graphics.Rect?>(null) }
    var boardRecorder by remember { mutableStateOf<BoardMp4Recorder?>(null) }
    var isRecordingBoard by remember { mutableStateOf(false) }
    var recordingStatus by remember { mutableStateOf("Board recording तैयार नहीं है।") }
    val beginBoardRecording: (MediaProjection) -> Unit = { projection ->
        val bounds = boardCaptureBounds
        val activity = context as? ComponentActivity
        if (bounds == null || bounds.width() < 2 || bounds.height() < 2 || activity == null) {
            recordingStatus = "Board frame अभी उपलब्ध नहीं है।"
            projection.stop()
        } else {
            recordingStatus = "Board video + app audio recording शुरू हो रही है…"
            val capture = BoardMp4Recorder(context, activity.window, android.graphics.Rect(bounds), projection) { uri, error ->
                isRecordingBoard = false
                boardRecorder = null
                recordingStatus = if (uri != null) "Video + audio Movies/My Teacher में सेव हुआ: $uri" else "Recording error: $error"
            }
            boardRecorder = capture
            isRecordingBoard = true
            capture.start()
        }
    }
    val projectionManager = remember {
        context.getSystemService(android.content.Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }
    val projectionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            val activity = context as? ComponentActivity
            if (activity != null) {
                val projection = projectionManager.getMediaProjection(result.resultCode, data)
                if (projection != null) beginBoardRecording(projection)
                else recordingStatus = "MediaProjection शुरू नहीं हो सका।"
            } else recordingStatus = "MediaProjection activity उपलब्ध नहीं है।"
        } else recordingStatus = "Screen/audio capture अनुमति नहीं मिली।"
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
        else recordingStatus = "Audio permission नहीं मिली; audio recording शुरू नहीं हुई।"
    }
    var selectedPoint by remember { mutableStateOf("Full body") }
    var selectedExpression by remember { mutableStateOf("Neutral") }
    var teacherVisible by remember { mutableStateOf(false) }
    var selectedBodyLanguage by remember { mutableStateOf<String?>(null) }
    var scriptJson by remember { mutableStateOf("""{
  "lesson": "भारत का संविधान",
  "events": [
    {"time":0,"dialogue":"नमस्कार विद्यार्थियों।","expression":"smile","gesture":"welcome","gaze":"camera"},
    {"time":15,"dialogue":"अब इस चित्र को ध्यान से देखिए।","expression":"focused","gesture":"point_right","gaze":"board","media":"page_12.png","page_number":12,"board_layout":"left"}
  ]
}""") }
    var lessonName by remember { mutableStateOf("Untitled lesson") }
    var scriptEvents by remember { mutableStateOf<List<LessonScriptEvent>>(emptyList()) }
    var scriptStatus by remember { mutableStateOf("JSON Script import या Validate करें।") }
    var isPlaying by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var isTeacherSpeaking by remember { mutableStateOf(false) }
    var speechViseme by remember { mutableIntStateOf(20) }
    var activeSpeechText by remember { mutableStateOf("") }
    var currentEvent by remember { mutableIntStateOf(-1) }
    var activeScriptEvent by remember { mutableStateOf<LessonScriptEvent?>(null) }
    var scriptEventKey by remember { mutableIntStateOf(0) }
    var playbackJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var speechCompletion by remember { mutableStateOf<CompletableDeferred<String?>?>(null) }
    val scope = rememberCoroutineScope()
    val tts = remember {
        TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // Hindi is selected only when the installed Android TTS engine supports it.
            }
        }
    }
    DisposableEffect(tts) {
        // Route lesson speech as media playback so Android's user-consented
        // playback-capture pipeline can include the teacher voice in recordings.
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                Handler(Looper.getMainLooper()).post { isTeacherSpeaking = true }
            }
            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: android.graphics
.Rect?) {
                Handler(Looper.getMainLooper()).post {
                    val spoken = activeSpeechText.substring(start.coerceIn(0, activeSpeechText.length), end.coerceIn(0, activeSpeechText.length))
                    speechViseme = speechVisemeFor(spoken)
                }
            }
            override fun onDone(utteranceId: String?) {
                Handler(Looper.getMainLooper()).post {
                    isTeacherSpeaking = false
                    speechViseme = 20
                    speechCompletion?.complete(null)
                }
            }
            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                Handler(Looper.getMainLooper()).post {
                    isTeacherSpeaking = false
                    speechViseme = 20
                    speechCompletion?.complete("TTS playback was stopped before the utterance completed")
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                Handler(Looper.getMainLooper()).post {
                    isTeacherSpeaking = false
                    speechViseme = 20
                    speechCompletion?.complete("Android TTS engine failed while speaking")
                }
            }
        })
        onDispose { tts.stop(); tts.shutdown() }
    }
    val importScript = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("File पढ़ी नहीं जा सकी")
            }.onSuccess { scriptJson = it; scriptStatus = "JSON लोड हुआ। Validate करें।" }
                .onFailure { scriptStatus = "Import error: ${it.message}" }
        }
    }
    val exportScript = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(scriptJson) }
                ?: error("File save नहीं हो सकी")
            scriptStatus = "JSON file export हो गई।"
        }.onFailure { scriptStatus = "Export error: ${it.message}" }
    }
    fun stopScript() {
        playbackJob?.cancel()
        playbackJob = null
        isPlaying = false
        isPaused = false
        activeScriptEvent = null
        tts.stop()
        isTeacherSpeaking = false
        speechViseme = 20
    }
    fun validateScript(): Boolean = runCatching {
        val parsed = parseLessonScript(scriptJson)
        require(parsed.second.isNotEmpty()) { "events खाली हैं" }
        require(parsed.second.all { it.timeSeconds >= 0L }) { "time negative नहीं हो सकता" }
        require(parsed.second.zipWithNext().all { (a, b) -> b.timeSeconds >= a.timeSeconds }) { "events का time क्रम से बढ़ना चाहिए; JSON का क्रम ही playback क्रम रहेगा" }
        val allowedExpressions = setOf(
            "neutral", "normal", "serious", "focused", "thinking", "smile", "smiling",
            "happy", "laugh", "laughing", "sad", "cry", "crying", "pain", "hurt",
            "angry", "anger", "confused", "confusion", "surprised", "surprise", "fear",
            "afraid", "disgusted", "disgust", "contempt", "smirk", "flirty", "scream",
            "shout", "tired", "bored", "shy", "explaining", "motivating"
        )
        val allowedGestures = setOf(
            "", "welcome", "open_palms", "explain_open", "point_right", "point",
            "point_image", "point_at_board", "count", "counting", "nod", "head_nod",
            "thumbs_up", "agree", "write", "writing", "write_on_board", "talk",
            "explain", "talk_with_hands", "point_one_hand", "listen", "question_pause",
            "listen_answer", "walk_and_talk", "natural_motion", "walk", "walking",
            "walk_to_board", "turn", "turn_back", "turn_to_board", "sit", "sitting",
            "stand", "standing", "idle"
        )
        val allowedVoices = setOf("", "hindi", "hi", "hi-in", "english", "en", "en-us", "en-gb", "hinglish", "hi-en", "natural")
        val allowedDeliveries = setOf("natural", "question", "questioning", "serious", "motivational", "motivation", "storytelling", "story", "emotional", "emotional_delivery")
        val allowedGazes = setOf("camera", "students", "student", "audience", "board", "toward_board", "look_board", "listen", "student_answer")
        val allowedTeachers = setOf("", "on", "true", "show", "visible", "off", "false", "hide", "hidden")
        // Keep validation in exact sync with the runtime action dispatcher below.
        // Previously accepted names with no dispatcher branch silently did nothing.
        val allowedBoardActions = setOf(
            "", "formula", "formula_editor", "insert_formula", "geometry", "geometry_diagram", "insert_geometry",
            "graph", "plot_graph", "linear_graph", "science_diagram", "science", "human_body_diagram", "human_body",
            "map", "insert_map", "history_timeline", "timeline", "insert_timeline", "select", "select_tool",
            "pan", "pan_tool", "pen", "draw", "marker", "highlighter", "highlight_tool", "eraser", "erase_tool",
            "full_eraser", "line", "dotted_line", "dashed_line", "circle_tool", "rectangle", "triangle", "arrow",
            "zoom_in", "zoom_out", "reset_view", "set_ink", "ink_settings", "set_text_style", "text_style",
            "new_board", "fullscreen", "enter_fullscreen", "exit_fullscreen", "next_page", "previous_page", "prev_page",
            "insert_page", "new_page", "clear_ink", "undo_ink", "redo_ink", "delete_target", "delete_asset",
            "lock_target", "unlock_target", "toggle_lock", "copy_target", "copy_asset", "paste_target", "paste_asset",
            "layer_up", "layer_down", "move_target", "set_scale", "set_rotation", "set_caption", "crop_reset",
            "multi_select_on", "multi_select_off", "group_target", "ungroup_target", "undo_asset", "redo_asset",
            "delete_page", "duplicate_target", "duplicate_asset", "rotate_target", "rotate_asset", "resize_target",
            "resize_asset", "stroke", "draw_path", "write", "write_text", "text", "type", "circle", "highlight",
            "underline", "erase", "clear"
        )
        val allowedCameras = setOf("wide")
        parsed.second.forEachIndexed { index, event ->
            val n = index + 1
            require(event.expression.trim().lowercase(Locale.ROOT) in allowedExpressions) {
                "Event $n: unsupported expression '${event.expression}'"
            }
            require(event.gesture.trim().lowercase(Locale.ROOT) in allowedGestures) {
                "Event $n: unsupported gesture '${event.gesture}'"
            }
            require(event.voice.trim().lowercase(Locale.ROOT) in allowedVoices) {
                "Event $n: unsupported voice '${event.voice}'"
            }
            val requestedTtsLocale = when (event.voice.trim().lowercase(Locale.ROOT)) {
                "english", "en", "en-us", "en-gb" -> Locale.US
                else -> Locale("hi", "IN")
            }
            require(tts.isLanguageAvailable(requestedTtsLocale) >= TextToSpeech.LANG_AVAILABLE) {
                "Event $n: चुनी गई भाषा '${event.voice.ifBlank { "Hindi" }}' इस फोन के TTS engine में उपलब्ध नहीं है; script रोकी गई।"
            }
            if (event.voiceName.isNotBlank()) {
                val exactVoice = tts.voices.orEmpty().firstOrNull { it.name == event.voiceName }
                require(exactVoice != null) {
                    "Event $n: voice_name '${event.voiceName}' इस फोन के TTS engine में उपलब्ध नहीं है"
                }
                require(exactVoice.locale.language == requestedTtsLocale.language) {
                    "Event $n: voice_name '${event.voiceName}' चुनी गई भाषा '${event.voice}' से मेल नहीं खाता"
                }
            }
            require(event.delivery.trim().lowercase(Locale.ROOT) in allowedDeliveries) {
                "Event $n: unsupported voice delivery '${event.delivery}'"
            }
            require(event.gaze.trim().lowercase(Locale.ROOT) in allowedGazes) {
                "Event $n: unsupported gaze '${event.gaze}'"
            }
            require(event.teacher.trim().lowercase(Locale.ROOT) in allowedTeachers) {
                "Event $n: unsupported teacher visibility '${event.teacher}'"
            }
            val normalizedBoardAction = event.boardAction.trim().lowercase(Locale.ROOT)
            require(normalizedBoardAction in allowedBoardActions) {
                "Event $n: unsupported board_action '${event.boardAction}'"
            }
            require(event.boardIndex in -1..19) {
                "Event $n: board_index केवल -1 (current) या 0 से 19 तक हो सकता है"
            }
            require(event.pageNumber == null || event.pageNumber in 0..499) {
                "Event $n: page_number 0 से 499 के बीच होना चाहिए"
            }
            require(event.pageCount == null || event.pageCount in 1..500) {
                "Event $n: page_count 1 से 500 के बीच होना चाहिए"
            }
            val targetRequiredActions = setOf(
                "delete_target", "delete_asset", "lock_target", "unlock_target", "toggle_lock",
                "copy_target", "copy_asset", "layer_up", "layer_down", "move_target", "set_scale",
                "set_rotation", "set_caption", "crop_reset", "group_target", "ungroup_target",
                "duplicate_target", "duplicate_asset", "rotate_target", "rotate_asset",
                "resize_target", "resize_asset"
            )
            if (normalizedBoardAction in targetRequiredActions) {
                require(event.target.isNotBlank()) {
                    "Event $n: board_action '${event.boardAction}' के लिए target देना जरूरी है"
                }
            }
            if (normalizedBoardAction in setOf("stroke", "draw_path")) {
                require(event.strokePoints.size >= 2) { "Event $n: stroke_points में कम-से-कम 2 [x,y] points जरूरी हैं" }
            }
            if (event.mediaUri.isNotBlank()) {
                val mediaScheme = Uri.parse(event.mediaUri).scheme
                require(mediaScheme in setOf("content", "file")) {
                    "Event $n: media_uri में फोन का content:// या file:// URI देना जरूरी है"
                }
            }
            
            if (normalizedBoardAction in setOf("write", "write_text", "text", "type", "formula", "formula_editor", "insert_formula")) {
                require(event.boardText.isNotBlank() || event.target.isNotBlank()) {
                    "Event $n: board_action '${event.boardAction}' के लिए board_text या target में content देना जरूरी है"
                }
            }
            if (normalizedBoardAction in setOf("move_target")) {
                require(event.value.toFloatOrNull() != null || event.value2.toFloatOrNull() != null) {
                    "Event $n: move_target के लिए value और/या value2 में numeric offset जरूरी है"
                }
            }
            if (normalizedBoardAction in setOf("set_scale", "set_rotation")) {
                require(event.value.toFloatOrNull() != null) {
                    "Event $n: ${event.boardAction} के लिए numeric value जरूरी है"
                }
            }
            if (normalizedBoardAction in setOf("set_ink", "ink_settings", "set_text_style", "text_style")) {
                require(event.value.isBlank() || event.value.toFloatOrNull() != null) {
                    "Event $n: ${event.boardAction} की value numeric होनी चाहिए"
                }
                require(event.value2.isBlank() || event.value2.toFloatOrNull() != null) {
                    "Event $n: ${event.boardAction} की value2 numeric होनी चाहिए"
                }
            }
            if (normalizedBoardAction in setOf("graph", "plot_graph", "linear_graph")) {
                require(event.value.isBlank() || event.value.toFloatOrNull() != null) {
                    "Event $n: graph slope (value) numeric होना चाहिए"
                }
                require(event.value2.isBlank() || event.value2.toFloatOrNull() != null) {
                    "Event $n: graph intercept (value2) numeric होना चाहिए"
                }
            }
require(event.camera.trim().lowercase(Locale.ROOT) in allowedCameras) {
                "Event $n: camera control is not implemented; only fixed wide framing is supported"
            }
        }
        lessonName = parsed.first
        scriptEvents = parsed.second
        scriptStatus = "${parsed.first}: ${parsed.second.size} events validated"
        true
    }.getOrElse {
        scriptEvents = emptyList()
        scriptStatus = "JSON error: ${it.message}"
        false
    }
    fun playScript() {
        if (scriptEvents.isEmpty() && !validateScript()) return
        stopScript()
        isPlaying = true
        isPaused = false
        playbackJob = scope.launch {
            val playbackStartedAt = android.os.SystemClock.elapsedRealtime()
            scriptEvents.forEachIndexed { index, event ->
                if (!isActive) return@launch
                val targetElapsed = event.timeSeconds.coerceAtMost(86_400L * 7L) * 1000L
                while (isActive) {
                    if (isPaused) { delay(100L); continue }
                    val remaining = targetElapsed - (android.os.SystemClock.elapsedRealtime() - playbackStartedAt)
                    if (remaining <= 0L) break
                    delay(minOf(100L, remaining))
                }
                while (isPaused && isActive) delay(100L)
                if (!isActive) return@launch
                currentEvent = index
                activeScriptEvent = event
                when (event.teacher.trim().lowercase(Locale.ROOT)) {
                    "on", "true", "show", "visible" -> teacherVisible = true
                    "off", "false", "hide", "hidden" -> teacherVisible = false
                }
                scriptEventKey += 1
                selectedExpression = scriptExpression(event.expression)
                val scriptBoardAction = event.boardAction.trim().lowercase(Locale.ROOT)
                val isScriptStroke = scriptBoardAction in setOf("stroke", "draw_path")
                // A timed board stroke and the teacher's writing pose begin in the same script event.
                selectedBodyLanguage = scriptGesture(event.gesture)
                    ?: if (isScriptStroke) scriptGesture("write") else scriptGaze(event.gaze)
                selectedPoint = when {
                    isScriptStroke -> "Writing"
                    else -> when (event.gesture.trim().lowercase(Locale.ROOT)) {
                    "walk_to_board" -> "Walk to board"
                    "turn_back", "turn_to_board" -> "Turn back"
                    "walk", "walking", "walk_and_talk" -> "Walking"
                    "turn" -> "Turning"
                    "write", "writing", "write_on_board" -> "Writing"
                    "sit", "sitting" -> "Sitting"
                    "stand", "standing", "idle" -> "Standing"
                    else -> "Full body"
                    }
                }
                if (event.dialogue.isNotBlank()) {
                    if (event.pauseBeforeMs > 0L) delay(event.pauseBeforeMs)
                    val delivery = event.delivery.trim().lowercase(Locale.ROOT)
                    val deliveryRate = when (delivery) {
                        "question", "questioning" -> 0.96f
                        "serious" -> 0.92f
                        "motivational", "motivation" -> 1.04f
                        "storytelling", "story" -> 0.90f
                        "emotional", "emotional_delivery" -> 0.94f
                        else -> 1.0f
                    }
                    val deliveryPitch = when (delivery) {
                        "question", "questioning" -> 1.06f
                        "serious" -> 0.94f
                        "motivational", "motivation" -> 1.05f
                        "storytelling", "story" -> 0.97f
                        "emotional", "emotional_delivery" -> 1.02f
                        else -> 1.0f
                    }
                    tts.setSpeechRate((event.voiceSpeed * deliveryRate).coerceIn(0.5f, 2.0f))
                    tts.setPitch((event.voicePitch * deliveryPitch).coerceIn(0.5f, 2.0f))
                    val selectedLocale = when (event.voice.trim().lowercase(Locale.ROOT)) {
                        "english", "en", "en-us", "en-gb" -> Locale.US
                        else -> Locale("hi", "IN")
                    }
                    val languageStatus = tts.setLanguage(selectedLocale)
                    if (languageStatus < TextToSpeech.LANG_AVAILABLE) {
                        scriptStatus = "Event ${index + 1}: TTS भाषा उपलब्ध नहीं; कोई दूसरी भाषा चुनकर script फिर validate करें।"
                        isPlaying = false
                        return@launch
                    }
                    val installedVoices = tts.voices.orEmpty().filter { it.locale.language == selectedLocale.language }
                    val requestedVoice = installedVoices.firstOrNull { it.name == event.voiceName }
                    val preferredVoice = requestedVoice ?: installedVoices
                        .filter { !it.isNetworkConnectionRequired }
                        .maxByOrNull { it.quality }
                    if (preferredVoice != null) tts.voice = preferredVoice
                    activeSpeechText = event.dialogue
                    speechViseme = 20
                    val completion = CompletableDeferred<String?>()
                    speechCompletion = completion
                    val speechParams = Bundle().apply {
                        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, event.voiceVolume)
                    }
                    val speakResult = tts.speak(event.dialogue, TextToSpeech.QUEUE_FLUSH, speechParams, "lesson_event_${index}")
                    if (speakResult == TextToSpeech.ERROR) completion.complete("Android TTS rejected event ${index + 1}")
                    val speechWaitLimit = (event.dialogue.length.toLong() * 500L + 120_000L).coerceIn(120_000L, 600_000L)
                    val speechResult = withTimeoutOrNull(speechWaitLimit) { completion.await() }
                    if (speechCompletion === completion) speechCompletion = null
                    if (speechResult == null) {
                        tts.stop()
                        isTeacherSpeaking = false
                        isPlaying = false
                        scriptStatus = "Event ${index + 1}: TTS timeout; script रोक दी गई—अगले dialogue पर चुपचाप नहीं जाएगी।"
                        return@launch
                    }
                    if (speechResult.isNotBlank()) {
                        tts.stop()
                        isTeacherSpeaking = false
                        isPlaying = false
                        scriptStatus = "Event ${index + 1}: $speechResult; script रोक दी गई।"
                        return@launch
                    }
                }
            }
            isPlaying = false
            scriptStatus = "Script playback events पूरे हुए।"
        }
    }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF030914)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // New dark studio header; the previous plain vertical header is removed.
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF071426))
                    .border(1.dp, Color(0xFF168BFF), RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("🎓", fontSize = 28.sp)
                    Column {
                        Text("DRS Study World", color = Color.White, style = MaterialTheme.typography.titleLarge)
                        Text("My Teacher — Digital Board", color = Color(0xFFFFE500), style = MaterialTheme.typography.labelLarge)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("My Teacher", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    Switch(checked = teacherVisible, onCheckedChange = { teacherVisible = it })
                }
            }

            // Board remains the central teaching canvas. Its media import and page tools
            // remain connected to the existing board state and script event engine.
            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(2.dp, Color(0xFF159BFF), RoundedCornerShape(12.dp))
                    .background(Color(0xFF00101D))
                    .padding(3.dp)
            ) {
                DigitalClassroomBoard(
                    selectedPoint, selectedExpression, selectedBodyLanguage,
                    activeScriptEvent, scriptEventKey, isTeacherSpeaking, speechViseme,
                    teacherVisible = teacherVisible,
                    onBoardBoundsChanged = { boardCaptureBounds = it }
                )
            }

            // Dedicated recording strip.
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF071426))
                    .border(1.dp, Color(0xFF147BDF), RoundedCornerShape(14.dp))
                    .padding(7.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Button(
                    onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
                        } else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    enabled = !isRecordingBoard,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C))
                ) { Text("● Recording Start", color = Color.White) }
                OutlinedButton(
                    onClick = { boardRecorder?.stop() },
                    enabled = isRecordingBoard,
                    modifier = Modifier.weight(1f)
                ) { Text("■ Recording Stop") }
            }

            // New Script Editor panel. The text is not truncated by a character/line
            // counter; maxLines controls only the visible editor height, not script size.
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0xFF071426))
                    .border(1.dp, Color(0xFF168BFF), RoundedCornerShape(15.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("〈/〉  Script Editor", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Button(onClick = { playScript() }, enabled = !isPlaying) { Text("▶ Run") }
                }
                OutlinedTextField(
                    value = scriptJson,
                    onValueChange = { scriptJson = it; scriptStatus = "Script बदली गई है — Run से पहले Validate करें।" },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 210.dp),
                    label = { Text("Lesson JSON — unlimited events (device memory सीमा लागू)") },
                    minLines = 10,
                    maxLines = 18,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (!isPaused) { isPaused = true; tts.stop() }
                            else {
                                isPaused = false
                                val event = activeScriptEvent
                                if (event != null && event.dialogue.isNotBlank()) tts.speak(event.dialogue, TextToSpeech.QUEUE_FLUSH, null, "lesson_resume_${currentEvent}")
                            }
                        },
                        enabled = isPlaying,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (isPaused) "Resume" else "Pause") }
                }
                Text(scriptStatus, color = Color(0xFFB7D9FF), style = MaterialTheme.typography.bodySmall)
                Text(recordingStatus, color = Color(0xFFB7D9FF), style = MaterialTheme.typography.bodySmall)
                if (scriptEvents.isNotEmpty()) {
                    Text("Validated: ${scriptEvents.size} events • ${scriptEvents.last().timeSeconds}s timeline", color = Color(0xFF9CCBFF), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
