package com.flowsmart.fitcheck

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val FcBrand = Color(0xFF2F66C8)
private val FcPale = Color(0xFFDCE9FD)
private val FcInk = Color(0xFF1F1F24)
private val FcBlue = Color(0xFF1E88FF)
private val FcGreen = Color(0xFF16A34A)
private val FcYellow = Color(0xFFF5A800)
private val FcRed = Color(0xFFF84860)

private data class BmiRecord(
    val bmi: Float,
    val weight: Float,
    val height: Float,
    val category: String,
    val timestamp: Long
)

private fun categoryOf(v: Float): String = when {
    v < 18.5f -> "Underweight"
    v < 25f -> "Normal Weight"
    v < 30f -> "Overweight"
    else -> "Obese"
}

private fun colorOf(category: String): Color = when (category) {
    "Underweight" -> FcBlue
    "Normal Weight" -> FcGreen
    "Overweight" -> FcYellow
    else -> FcRed
}

@Composable
fun FitCheckBmiScreen(onLogout: () -> Unit) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    val db = remember { FirebaseFirestore.getInstance() }

    var weight by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var bmi by remember { mutableStateOf<Float?>(null) }
    var history by remember { mutableStateOf(listOf<BmiRecord>()) }

    DisposableEffect(uid) {
        if (uid == null) {
            onDispose { }
        } else {
            val reg = db.collection("users").document(uid).collection("bmi_history")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(50)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        history = snap.documents.mapNotNull { d ->
                            val b = d.getDouble("bmi") ?: return@mapNotNull null
                            BmiRecord(
                                bmi = b.toFloat(),
                                weight = (d.getDouble("weight") ?: 0.0).toFloat(),
                                height = (d.getDouble("height") ?: 0.0).toFloat(),
                                category = d.getString("category") ?: "",
                                timestamp = d.getLong("timestamp") ?: 0L
                            )
                        }
                    }
                }
            onDispose { reg.remove() }
        }
    }

    fun calculate() {
        val w = weight.toFloatOrNull()
        val h = height.toFloatOrNull()
        if (w != null && h != null && w > 0f && h > 0f) {
            val m = h / 100f
            val result = w / (m * m)
            bmi = result
            if (uid != null) {
                db.collection("users").document(uid).collection("bmi_history").add(
                    mapOf(
                        "bmi" to result.toDouble(),
                        "weight" to w.toDouble(),
                        "height" to h.toDouble(),
                        "category" to categoryOf(result),
                        "timestamp" to System.currentTimeMillis()
                    )
                )
            }
        } else {
            bmi = null
        }
    }

    val value = bmi
    val category = if (value == null) "Enter your details" else categoryOf(value)
    val categoryColor = if (value == null) Color.Gray else colorOf(category)
    val fraction = when {
        value == null -> 0f
        value < 18.5f -> ((value - 10f) / 8.5f).coerceIn(0f, 1f) * 0.25f
        value < 25f -> 0.25f + (value - 18.5f) / 6.5f * 0.25f
        value < 30f -> 0.5f + (value - 25f) / 5f * 0.25f
        else -> 0.75f + ((value - 30f) / 10f).coerceIn(0f, 1f) * 0.25f
    }
    val gaugeColors = listOf(FcBlue, FcGreen, FcYellow, FcRed)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        TextButton(onClick = onLogout) { Text("Log out", color = FcBrand) }

        // ---------- HEADER ----------
        Box(Modifier.fillMaxWidth().height(290.dp)) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 20.dp, y = 50.dp)
                    .size(210.dp)
                    .background(FcPale.copy(alpha = 0.6f), CircleShape)
            )
            Image(
                painter = painterResource(id = R.drawable.hero_muscle),
                contentDescription = "Fit character",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .width(190.dp)
                    .height(250.dp)
            )
            Column(Modifier.align(Alignment.TopStart)) {
                Image(
                    painter = painterResource(id = R.drawable.fitcheck_logo),
                    contentDescription = "FitCheck logo",
                    modifier = Modifier.height(56.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = FcInk)) { append("Know Your\n") }
                        withStyle(SpanStyle(color = FcBrand)) { append("BMI") }
                        withStyle(SpanStyle(color = FcInk)) { append(", Live\n") }
                        withStyle(SpanStyle(color = FcBrand)) { append("Healthier!") }
                    },
                    fontSize = 32.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // ---------- FORM CARD ----------
        Column(
            Modifier
                .fillMaxWidth()
                .border(2.dp, FcInk, RoundedCornerShape(24.dp))
                .padding(16.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(FcPale, RoundedCornerShape(50))
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Calculate Your BMI", color = FcBrand, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Your Weight", fontWeight = FontWeight.Bold, color = FcInk)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        trailingIcon = { Text("kg", color = FcBrand) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text("Height", fontWeight = FontWeight.Bold, color = FcInk)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = height,
                        onValueChange = { height = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        trailingIcon = { Text("cm", color = FcBrand) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(FcPale)
                    .clickable { calculate() }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Calculate BMI  ›", color = FcBrand, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }

        Spacer(Modifier.height(24.dp))

        // ---------- GAUGE ----------
        Box(
            Modifier.fillMaxWidth().height(150.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(Modifier.width(280.dp).height(150.dp)) {
                val stroke = 38.dp.toPx()
                val diameter = size.width - stroke
                val topLeft = Offset(stroke / 2, stroke / 2)
                gaugeColors.forEachIndexed { i, c ->
                    drawArc(
                        color = c,
                        startAngle = 180f + i * 45f + 1f,
                        sweepAngle = 43f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(stroke)
                    )
                }
                if (value != null) {
                    val angle = (180.0 + 180.0 * fraction) * PI / 180.0
                    val r = diameter / 2f
                    val cx = size.width / 2f
                    val cy = size.width / 2f
                    val p = Offset(cx + (r * cos(angle)).toFloat(), cy + (r * sin(angle)).toFloat())
                    drawCircle(Color.White, radius = 14.dp.toPx(), center = p)
                    drawCircle(FcInk, radius = 14.dp.toPx(), center = p, style = Stroke(3.dp.toPx()))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (value == null) "--" else String.format("%.1f", value),
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = FcInk
                )
                Text("BMI", color = Color.Gray, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = category,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(categoryColor, RoundedCornerShape(50))
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }

        Spacer(Modifier.height(20.dp))
        Text("BMI Categories", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = FcInk)
        Spacer(Modifier.height(10.dp))

        // ---------- CATEGORY CARDS ----------
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FcCategoryCard("Underweight", "< 18.5", FcBlue, Modifier.weight(1f))
            FcCategoryCard("Normal", "18.5 - 24.9", FcGreen, Modifier.weight(1f))
            FcCategoryCard("Overweight", "25 - 29.9", FcYellow, Modifier.weight(1f))
            FcCategoryCard("Obese", "≥ 30", FcRed, Modifier.weight(1f))
        }

        Spacer(Modifier.height(18.dp))

        // ---------- COLOR BAR ----------
        Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.CenterStart) {
            Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50))) {
                gaugeColors.forEach { Box(Modifier.weight(1f).fillMaxHeight().background(it)) }
            }
            if (value != null) {
                val f = fraction.coerceIn(0.02f, 0.98f)
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(f))
                    Box(
                        Modifier
                            .size(20.dp)
                            .background(Color.White, CircleShape)
                            .border(3.dp, FcInk, CircleShape)
                    )
                    Spacer(Modifier.weight(1f - f))
                }
            }
        }

        Spacer(Modifier.height(28.dp))

        // ---------- HISTORY ----------
        Text("My BMI History", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = FcInk)
        Spacer(Modifier.height(10.dp))
        if (history.isEmpty()) {
            Text(
                "No records yet. Calculate your BMI and it will be saved here.",
                color = Color.Gray,
                fontSize = 13.sp
            )
        } else {
            val fmt = remember { SimpleDateFormat("MMM dd, yyyy  hh:mm a", Locale.getDefault()) }
            history.forEach { rec ->
                val c = colorOf(rec.category)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .background(Color.White, RoundedCornerShape(14.dp))
                        .border(1.dp, c.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .background(c.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            String.format("%.1f", rec.bmi),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = FcInk
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(rec.category, fontWeight = FontWeight.Bold, color = c)
                        Text(
                            "${rec.weight} kg  •  ${rec.height} cm",
                            fontSize = 12.sp,
                            color = FcInk
                        )
                        Text(
                            fmt.format(Date(rec.timestamp)),
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun FcCategoryCard(title: String, range: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
            .border(1.5.dp, color, RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FcInk, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(range, fontSize = 10.sp, color = FcInk, textAlign = TextAlign.Center)
    }
}