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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { TeacherStudio() } }
    }
}

@Composable
private fun TeacherModelPreview() {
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
                    autoAnimate = true
                )
            } else {
                Text("Loading 3D teacher…", color = Color.White)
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
            TeacherModelPreview()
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
            Spacer(Modifier.height(6.dp))
            Text(
                "3D model preview and image-page board are integrated. Facial controls, body-action controls, PDF import, fixed camera and recording are not implemented yet.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.DarkGray
            )
        }
    }
}
