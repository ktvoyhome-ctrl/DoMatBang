package com.example.domatbang

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint as NativePaint
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

class MainActivity : ComponentActivity() {
    private lateinit var repository: PlanRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = PlanRepository(this)
        val initial = repository.loadAll().firstOrNull() ?: Plan()
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF145DA0), secondary = Color(0xFFFF9800))) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFFF4F6F9)) {
                    PlanScreen(initial, repository) { bitmap -> exportBitmap(bitmap) }
                }
            }
        }
    }

    private fun exportBitmap(bitmap: Bitmap) {
        val name = "mat-bang-${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DoMatBang")
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            Toast.makeText(this, "Không tạo được tệp ảnh", Toast.LENGTH_LONG).show()
            return
        }
        contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Toast.makeText(this, "Đã xuất ảnh vào Pictures/DoMatBang", Toast.LENGTH_LONG).show()
    }
}

private enum class EditorMode { INPUT, DRAW }

@Composable
private fun PlanScreen(initial: Plan, repository: PlanRepository, onExport: (Bitmap) -> Unit) {
    var plan by remember { mutableStateOf(initial) }
    var mode by remember { mutableStateOf(EditorMode.INPUT) }
    var selectedWall by remember { mutableIntStateOf(0) }
    var undo by remember { mutableStateOf(listOf<Plan>()) }
    var redo by remember { mutableStateOf(listOf<Plan>()) }
    var showSaveName by remember { mutableStateOf(false) }

    fun update(newPlan: Plan) {
        undo = undo + plan
        redo = emptyList()
        plan = newPlan
        repository.save(newPlan)
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("ĐO MẶT BẰNG HIỆN TRẠNG", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF12345A))
                Text("Nhập kích thước • Vẽ trực tiếp • Xuất bản vẽ", fontSize = 11.sp, color = Color.Gray)
            }
            TextButton(onClick = { showSaveName = true }) { Text("Đổi tên") }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().background(Color(0xFFE5EAF1), RoundedCornerShape(12.dp)).padding(4.dp)) {
            ModeButton("Nhập tường A/B/C/D", mode == EditorMode.INPUT, Modifier.weight(1f)) { mode = EditorMode.INPUT }
            ModeButton("Vẽ & sửa trực tiếp", mode == EditorMode.DRAW, Modifier.weight(1f)) { mode = EditorMode.DRAW }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { if (undo.isNotEmpty()) { redo = redo + plan; plan = undo.last(); undo = undo.dropLast(1); repository.save(plan) } }, enabled = undo.isNotEmpty()) { Text("↶ Undo") }
            OutlinedButton(onClick = { if (redo.isNotEmpty()) { undo = undo + plan; plan = redo.last(); redo = redo.dropLast(1); repository.save(plan) } }, enabled = redo.isNotEmpty()) { Text("↷ Redo") }
            Button(onClick = { val bmp = renderPlanBitmap(plan); onExport(bmp) }) { Text("Xuất PNG") }
        }
        Spacer(Modifier.height(8.dp))
        if (mode == EditorMode.INPUT) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1.08f)) {
                    Text("Thông số các tường", fontWeight = FontWeight.Bold)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(plan.walls.indices.toList()) { index ->
                            WallEditor(plan.walls[index], index, selectedWall == index,
                                onSelect = { selectedWall = index },
                                onChange = { changed -> update(plan.copy(walls = plan.walls.toMutableList().also { it[index] = changed })) })
                        }
                        item {
                            OutlinedButton(onClick = {
                                val label = ('A'.code + plan.walls.size).toChar().toString()
                                update(plan.copy(walls = plan.walls + Wall(label = label)))
                            }, modifier = Modifier.fillMaxWidth()) { Text("+ Thêm tường") }
                        }
                    }
                }
                Column(Modifier.weight(0.92f)) {
                    Text("Bản vẽ xem trước", fontWeight = FontWeight.Bold)
                    PlanPreview(plan, Modifier.fillMaxWidth().weight(1f))
                    Text("Đơn vị: mm", fontSize = 11.sp, color = Color.Gray)
                }
            }
        } else {
            DrawEditor(plan, Modifier.weight(1f), onPlanChange = ::update)
        }
        Text("Dữ liệu được lưu tự động trên thiết bị.", fontSize = 11.sp, color = Color.Gray)
    }
    if (showSaveName) {
        var name by remember { mutableStateOf(plan.name) }
        AlertDialog(
            onDismissRequest = { showSaveName = false },
            title = { Text("Tên mặt bằng") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { update(plan.copy(name = name.ifBlank { "Mặt bằng mới" })); showSaveName = false }) { Text("Lưu") } },
            dismissButton = { TextButton(onClick = { showSaveName = false }) { Text("Hủy") } }
        )
    }
}

@Composable
private fun ModeButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    if (selected) Button(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) { Text(label, fontSize = 11.sp) }
    else TextButton(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) { Text(label, fontSize = 11.sp) }
}

@Composable
private fun NumberField(label: String, value: Float, onValue: (Float) -> Unit, modifier: Modifier = Modifier) {
    var text by remember(value) { mutableStateOf(if (value == value.toLong().toFloat()) value.toLong().toString() else value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' || c == '-' }; it.toFloatOrNull()?.let(onValue) },
        label = { Text(label, fontSize = 10.sp) },
        modifier = modifier,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp)
    )
}

@Composable
private fun WallEditor(wall: Wall, index: Int, selected: Boolean, onSelect: () -> Unit, onChange: (Wall) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFFE7F1FC) else Color.White),
        onClick = onSelect
    ) {
        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Tường ${wall.label}", fontWeight = FontWeight.Bold, color = Color(0xFF174A78))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                NumberField("Dài (mm)", wall.lengthMm, { onChange(wall.copy(lengthMm = it.coerceAtLeast(0f))) }, Modifier.weight(1f))
                NumberField("Dày (mm)", wall.thicknessMm, { onChange(wall.copy(thicknessMm = it.coerceAtLeast(0f))) }, Modifier.weight(1f))
            }
            NumberField("Độ lệch cuối đoạn (mm) ±", wall.endOffsetMm, { onChange(wall.copy(endOffsetMm = it)) }, Modifier.fillMaxWidth())
            val total = wall.lengthMm.coerceAtLeast(0f)
            wall.openings.forEachIndexed { oi, opening ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (opening.type == OpeningType.DOOR) "Cửa đi" else "Cửa sổ", Modifier.weight(1f), fontSize = 11.sp)
                    NumberField("Từ đầu tường", opening.offsetMm, { v -> onChange(wall.copy(openings = wall.openings.toMutableList().also { it[oi] = opening.copy(offsetMm = v.coerceIn(0f, total)) })) }, Modifier.weight(1f))
                    NumberField("Rộng", opening.widthMm, { v -> onChange(wall.copy(openings = wall.openings.toMutableList().also { it[oi] = opening.copy(widthMm = v.coerceAtLeast(0f)) })) }, Modifier.weight(1f))
                    TextButton(onClick = { onChange(wall.copy(openings = wall.openings.filterIndexed { i, _ -> i != oi })) }) { Text("×") }
                }
            }
            Row {
                TextButton(onClick = { onChange(wall.copy(openings = wall.openings + Opening(type = OpeningType.DOOR, offsetMm = (total * 0.25f).coerceAtLeast(0f))) ) }) { Text("+ Cửa đi", fontSize = 11.sp) }
                TextButton(onClick = { onChange(wall.copy(openings = wall.openings + Opening(type = OpeningType.WINDOW, offsetMm = (total * 0.5f).coerceAtLeast(0f))) ) }) { Text("+ Cửa sổ", fontSize = 11.sp) }
            }
            val occupied = wall.openings.sumOf { it.widthMm.toDouble() }.toFloat()
            Text("Tổng dài: ${total.toInt()} mm • Tổng ô mở: ${occupied.toInt()} mm • Tường còn: ${(total - occupied).coerceAtLeast(0f).toInt()} mm", fontSize = 10.sp, color = Color.DarkGray)
        }
    }
}

private fun wallPoints(plan: Plan): List<Offset> {
    val walls = plan.walls
    if (walls.isEmpty()) return emptyList()
    val result = mutableListOf(Offset.Zero)
    var current = Offset.Zero
    val dirs = listOf(Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f), Offset(0f, -1f))
    walls.forEachIndexed { i, wall ->
        val dir = dirs[i % 4]
        val len = wall.lengthMm.coerceAtLeast(0f)
        current += dir * len
        if (i == walls.lastIndex) current += Offset(0f, wall.endOffsetMm)
        result.add(current)
    }
    return result
}

@Composable
private fun PlanPreview(plan: Plan, modifier: Modifier = Modifier) {
    Canvas(modifier.background(Color.White, RoundedCornerShape(8.dp)).padding(6.dp)) {
        drawPlan(this, plan, size.width, size.height)
    }
}

@Composable
private fun DrawEditor(plan: Plan, modifier: Modifier, onPlanChange: (Plan) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var currentPoints by remember { mutableStateOf(listOf<Pair<Float, Float>>()) }
    var snap by remember { mutableStateOf(true) }
    var erase by remember { mutableStateOf(false) }
    var color by remember { mutableLongStateOf(0xFF1565C0) }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(selected = snap, onClick = { snap = !snap }, label = { Text("Snap lưới") })
            FilterChip(selected = erase, onClick = { erase = !erase }, label = { Text("Tẩy") })
            TextButton(onClick = { color = 0xFF1565C0 }) { Text("Xanh") }
            TextButton(onClick = { color = 0xFFD84315 }) { Text("Cam") }
            TextButton(onClick = { color = 0xFF212121 }) { Text("Đen") }
            TextButton(onClick = { scale = 1f; pan = Offset.Zero }) { Text("Đặt lại") }
        }
        Text("Kéo để vẽ • Chụm/mở hai ngón để zoom • Kéo nền bằng hai ngón để pan", fontSize = 10.sp, color = Color.Gray)
        Canvas(
            Modifier.fillMaxSize().background(Color.White, RoundedCornerShape(10.dp))
                .pointerInput(scale, pan) {
                    detectTransformGestures { centroid, panChange, zoomChange, _ ->
                        scale = (scale * zoomChange).coerceIn(0.25f, 6f)
                        pan += panChange
                    }
                }
                .pointerInput(plan, snap, erase, color, scale, pan) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            val p = (pos - pan) / scale
                            val step = if (snap) 10f else 1f
                            val x = (p.x / step).roundToInt() * step
                            val y = (p.y / step).roundToInt() * step
                            currentPoints = listOf(x to y)
                        },
                        onDrag = { change, _ ->
                            val p = (change.position - pan) / scale
                            val step = if (snap) 10f else 1f
                            val x = (p.x / step).roundToInt() * step
                            val y = (p.y / step).roundToInt() * step
                            currentPoints = currentPoints + (x to y)
                        },
                        onDragEnd = {
                            if (currentPoints.size > 1) {
                                val updated = if (erase) plan.copy(sketch = plan.sketch.dropLast(1))
                                else plan.copy(sketch = plan.sketch + StrokePath(currentPoints, color))
                                onPlanChange(updated)
                            }
                            currentPoints = emptyList()
                        }
                    )
                }
        ) {
            drawContext.transform.translate(pan.x, pan.y)
            drawContext.transform.scale(scale, scale, Offset.Zero)
            val step = 25f
            var x = 0f
            while (x < size.width / scale + abs(pan.x)) { drawLine(Color(0xFFE8EDF2), Offset(x, 0f), Offset(x, size.height / scale), 0.7f); x += step }
            var y = 0f
            while (y < size.height / scale + abs(pan.y)) { drawLine(Color(0xFFE8EDF2), Offset(0f, y), Offset(size.width / scale, y), 0.7f); y += step }
            drawPlan(this, plan, size.width / scale, size.height / scale)
            plan.sketch.forEach { stroke ->
                if (stroke.points.size > 1) {
                    val path = Path().apply {
                        moveTo(stroke.points.first().first, stroke.points.first().second)
                        stroke.points.drop(1).forEach { lineTo(it.first, it.second) }
                    }
                    drawPath(path, Color(stroke.color), style = Stroke(width = 3f, cap = StrokeCap.Round))
                }
            }
            if (currentPoints.size > 1) {
                val path = Path().apply { moveTo(currentPoints.first().first, currentPoints.first().second); currentPoints.drop(1).forEach { lineTo(it.first, it.second) } }
                drawPath(path, Color(color), style = Stroke(width = 3f, cap = StrokeCap.Round))
            }
            drawContext.transform.scale(1f / scale, 1f / scale, Offset.Zero)
            drawContext.transform.translate(-pan.x, -pan.y)
        }
    }
}

private fun drawPlan(scope: androidx.compose.ui.graphics.drawscope.DrawScope, plan: Plan, width: Float, height: Float) {
    val points = wallPoints(plan)
    if (points.size < 2) return
    val minX = points.minOf { it.x }
    val maxX = points.maxOf { it.x }
    val minY = points.minOf { it.y }
    val maxY = points.maxOf { it.y }
    val rangeX = (maxX - minX).coerceAtLeast(1f)
    val rangeY = (maxY - minY).coerceAtLeast(1f)
    val scale = min((width - 40f) / rangeX, (height - 50f) / rangeY).coerceAtLeast(0.01f)
    val ox = (width - rangeX * scale) / 2f - minX * scale
    val oy = (height - rangeY * scale) / 2f - minY * scale
    fun map(p: Offset) = Offset(p.x * scale + ox, p.y * scale + oy)
    for (i in 0 until points.lastIndex) {
        val a = map(points[i])
        val b = map(points[i + 1])
        scope.drawLine(Color(0xFF263746), a, b, strokeWidth = 4f, cap = StrokeCap.Square)
        val mid = (a + b) / 2f
        scope.drawCircle(Color(0xFF145DA0), 3f, mid)
        val w = plan.walls.getOrNull(i)
        if (w != null) {
            val label = "${w.label}: ${w.lengthMm.toInt()} mm"
            scope.drawContext.canvas.nativeCanvas.drawText(label, mid.x + 4f, mid.y - 5f, NativePaint().apply { color = android.graphics.Color.DKGRAY; textSize = 11f; isAntiAlias = true })
            w.openings.forEach { opening ->
                val t = (opening.offsetMm / w.lengthMm.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val op = a + (b - a) * t
                scope.drawCircle(if (opening.type == OpeningType.DOOR) Color(0xFFE65100) else Color(0xFF00897B), 4f, op)
            }
        }
    }
    plan.sketch.forEach { stroke ->
        if (stroke.points.size > 1) {
            val path = Path().apply { moveTo(stroke.points.first().first, stroke.points.first().second); stroke.points.drop(1).forEach { lineTo(it.first, it.second) } }
            scope.drawPath(path, Color(stroke.color), style = Stroke(width = 2f))
        }
    }
}

private fun renderPlanBitmap(plan: Plan): Bitmap {
    val bitmap = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
    val canvas = NativeCanvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)
    val paint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(30, 45, 60)
        strokeWidth = 8f
        style = NativePaint.Style.STROKE
    }
    val points = wallPoints(plan)
    if (points.size >= 2) {
        val minX = points.minOf { it.x }; val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }; val maxY = points.maxOf { it.y }
        val sx = 1400f / (maxX - minX).coerceAtLeast(1f)
        val sy = 950f / (maxY - minY).coerceAtLeast(1f)
        val scale = min(sx, sy)
        val ox = 100f - minX * scale + (1400f - (maxX - minX) * scale) / 2f
        val oy = 100f - minY * scale + (950f - (maxY - minY) * scale) / 2f
        fun px(p: Offset) = android.graphics.PointF(p.x * scale + ox, p.y * scale + oy)
        for (i in 0 until points.lastIndex) {
            val a = px(points[i]); val b = px(points[i + 1])
            canvas.drawLine(a.x, a.y, b.x, b.y, paint)
            val text = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.DKGRAY; textSize = 30f; style = NativePaint.Style.FILL }
            val wall = plan.walls.getOrNull(i)
            canvas.drawText("Tường ${wall?.label ?: ""}: ${wall?.lengthMm?.toInt() ?: 0} mm", (a.x + b.x) / 2f, (a.y + b.y) / 2f - 18f, text)
        }
    }
    val title = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 42f; style = NativePaint.Style.FILL; typeface = android.graphics.Typeface.DEFAULT_BOLD }
    canvas.drawText(plan.name, 70f, 65f, title)
    return bitmap
}
