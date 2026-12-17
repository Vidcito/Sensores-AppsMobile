package com.example.sensores

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.toColorInt
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sqrt
import androidx.core.graphics.withTranslation

class MazeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Sensor & Physics State
    private var tiltX = 0f // inclinación acumulada sobre el eje X (rad)
    private var tiltY = 0f // inclinación acumulada sobre el eje Y (rad)
    private var lastSensorNanos = 0L

    private var ballX = 0f
    private var ballY = 0f
    private var vx = 0f
    private var vy = 0f
    private var ballRadius = 0f

    private var startPos = PointF()
    private var goalPos = PointF()
    private var goalRadius = 0f

    // Layout elements (Pixel coordinates)
    private val wallsPx = mutableListOf<RectF>()
    private val holesPx = mutableListOf<HolePx>()

    private var isGameActive = true
    private var isWon = false
    private var lastFrameTimeNanos = 0L

    var onGoalReachedListener: (() -> Unit)? = null
    var onHoleFellListener: (() -> Unit)? = null

    // Paints
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wallBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val holePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val holeRimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val goalBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val goalBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val startBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ballShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ballHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private companion object {
        const val MAX_TILT = 0.5f // unos 29 grados
    }

    data class HolePx(val x: Float, val y: Float, val radius: Float)

    init {
        bgPaint.color = "#0F172A".toColorInt() // Dark modern slate background

        wallPaint.color = "#334155".toColorInt()
        wallPaint.style = Paint.Style.FILL

        wallBorderPaint.color = "#64748B".toColorInt()
        wallBorderPaint.style = Paint.Style.STROKE
        wallBorderPaint.strokeWidth = 4f

        holePaint.color = "#090D16".toColorInt()
        holePaint.style = Paint.Style.FILL

        holeRimPaint.color = "#EF4444".toColorInt() // Warning red rim
        holeRimPaint.style = Paint.Style.STROKE
        holeRimPaint.strokeWidth = 5f

        goalBgPaint.color = "#10B981".toColorInt() // Vibrant green
        goalBgPaint.style = Paint.Style.FILL

        goalBorderPaint.color = "#34D399".toColorInt()
        goalBorderPaint.style = Paint.Style.STROKE
        goalBorderPaint.strokeWidth = 6f

        startBgPaint.color = "#3B82F6".toColorInt()
        startBgPaint.style = Paint.Style.STROKE
        startBgPaint.strokeWidth = 4f
        startBgPaint.pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)

        ballShadowPaint.color = Color.argb(80, 0, 0, 0)

        ballPaint.color = "#FF6D00".toColorInt() // Vibrant orange marble

        ballHighlightPaint.color = Color.argb(200, 255, 255, 255)
        ballHighlightPaint.style = Paint.Style.FILL

        textPaint.color = Color.WHITE
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return

        val minDim = min(w, h).toFloat()
        ballRadius = minDim * 0.038f
        goalRadius = ballRadius * 1.5f

        ballPaint.shader = RadialGradient(
            -ballRadius * 0.3f,
            -ballRadius * 0.3f,
            ballRadius * 1.3f,
            intArrayOf("#FF9800".toColorInt(), "#E65100".toColorInt()),
            floatArrayOf(0.0f, 1.0f),
            Shader.TileMode.CLAMP
        )

        buildMazeLayout(w.toFloat(), h.toFloat())
        resetGame()
    }

    private fun buildMazeLayout(w: Float, h: Float) {
        wallsPx.clear()
        holesPx.clear()

        val margin = min(w, h) * 0.04f
        val wallThickness = min(w, h) * 0.035f

        // 1. Boundary Outer Walls
        wallsPx.add(RectF(margin, margin, w - margin, margin + wallThickness)) // Top
        wallsPx.add(RectF(margin, h - margin - wallThickness, w - margin, h - margin)) // Bottom
        wallsPx.add(RectF(margin, margin, margin + wallThickness, h - margin)) // Left
        wallsPx.add(RectF(w - margin - wallThickness, margin, w - margin, h - margin)) // Right

        // Inner Labyrinth Walls (Normalized percentages of inner playable width and height)
        val left = margin + wallThickness
        val right = w - margin - wallThickness
        val top = margin + wallThickness
        val bottom = h - margin - wallThickness
        val pw = right - left
        val ph = bottom - top

        // Inner Wall 1 (Top Left corridor)
        wallsPx.add(RectF(left, top + ph * 0.20f, left + pw * 0.72f, top + ph * 0.20f + wallThickness))
        // Inner Wall 2 (Right corridor)
        wallsPx.add(RectF(left + pw * 0.28f, top + ph * 0.40f, right, top + ph * 0.40f + wallThickness))
        // Inner Wall 3 (Left corridor)
        wallsPx.add(RectF(left, top + ph * 0.60f, left + pw * 0.72f, top + ph * 0.60f + wallThickness))
        // Inner Wall 4 (Bottom divider vertical)
        wallsPx.add(RectF(left + pw * 0.50f, top + ph * 0.60f, left + pw * 0.50f + wallThickness, top + ph * 0.66f))
        // Inner Wall 5 (Bottom corridor)
        wallsPx.add(RectF(left + pw * 0.20f, top + ph * 0.80f, right, top + ph * 0.80f + wallThickness))

        // Trap Holes (Strategic placements in corridors)
        val holeRadius = ballRadius * 1.15f
        holesPx.add(HolePx(left + pw * 0.85f, top + ph * 0.06f, holeRadius)) // Top right trap
        holesPx.add(HolePx(left + pw * 0.15f, top + ph * 0.26f, holeRadius)) // Left passage trap
        holesPx.add(HolePx(left + pw * 0.85f, top + ph * 0.46f, holeRadius)) // Right passage trap
        holesPx.add(HolePx(left + pw * 0.25f, top + ph * 0.66f, holeRadius)) // Lower trap

        // Start & Goal Positions
        startPos.set(left + pw * 0.15f, top + ph * 0.10f)
        goalPos.set(left + pw * 0.15f, top + ph * 0.90f)
    }

    // El giroscopio mide velocidad de giro: se integra en el tiempo para obtener la inclinación
    fun setGyroValues(gx: Float, gy: Float, timestampNanos: Long) {
        if (lastSensorNanos != 0L) {
            val dt = ((timestampNanos - lastSensorNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            tiltX = (tiltX + gx * dt).coerceIn(-MAX_TILT, MAX_TILT)
            tiltY = (tiltY + gy * dt).coerceIn(-MAX_TILT, MAX_TILT)
        }
        lastSensorNanos = timestampNanos
    }

    fun resetTilt() {
        tiltX = 0f
        tiltY = 0f
        lastSensorNanos = 0L
    }

    fun setGameActive(active: Boolean) {
        this.isGameActive = active
        if (active) {
            lastFrameTimeNanos = System.nanoTime()
            invalidate()
        }
    }

    fun resetGame() {
        ballX = startPos.x
        ballY = startPos.y
        vx = 0f
        vy = 0f
        resetTilt()
        isWon = false
        lastFrameTimeNanos = System.nanoTime()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val widthF = width.toFloat()
        val heightF = height.toFloat()
        if (widthF <= 0f || heightF <= 0f) return

        // 1. Draw Background
        canvas.drawRect(0f, 0f, widthF, heightF, bgPaint)

        // 2. Draw Start Zone
        canvas.drawCircle(startPos.x, startPos.y, goalRadius, startBgPaint)

        // 3. Draw Goal Zone
        canvas.drawCircle(goalPos.x, goalPos.y, goalRadius, goalBgPaint)
        canvas.drawCircle(goalPos.x, goalPos.y, goalRadius, goalBorderPaint)
        canvas.drawCircle(goalPos.x, goalPos.y, goalRadius * 0.4f, goalBgPaint)

        // 4. Draw Trap Holes
        for (hole in holesPx) {
            canvas.drawCircle(hole.x, hole.y, hole.radius, holePaint)
            canvas.drawCircle(hole.x, hole.y, hole.radius, holeRimPaint)
        }

        // 5. Draw Walls
        for (wall in wallsPx) {
            canvas.drawRoundRect(wall, 12f, 12f, wallPaint)
            canvas.drawRoundRect(wall, 12f, 12f, wallBorderPaint)
        }

        // 6. Update Physics if active & not won
        val now = System.nanoTime()
        if (isGameActive && !isWon) {
            val dt = if (lastFrameTimeNanos == 0L) 0.016f
            else ((now - lastFrameTimeNanos) / 1_000_000_000f).coerceIn(0.005f, 0.05f)
            lastFrameTimeNanos = now

            updatePhysics(dt)
        }

        // 7. Draw Ball (Marble)
        // Shadow
        canvas.drawCircle(ballX + 4f, ballY + 6f, ballRadius, ballShadowPaint)

        // Sphere body & highlight (using translation to avoid allocations)
        canvas.withTranslation(ballX, ballY) {
            drawCircle(0f, 0f, ballRadius, ballPaint)
            drawCircle(
                -ballRadius * 0.35f,
                -ballRadius * 0.35f,
                ballRadius * 0.28f,
                ballHighlightPaint
            )
        }

        // 8. Win Overlay
        if (isWon) {
            textPaint.textSize = min(widthF, heightF) * 0.07f
            canvas.drawText("¡VICTORIA! 🏆", widthF / 2f, heightF / 2f, textPaint)
        }

        // 9. Loop Animation Frame
        if (isGameActive && !isWon) {
            postInvalidateOnAnimation()
        }
    }


    private fun updatePhysics(dt: Float) {
        // La inclinación acelera la canica; todo es proporcional al tamaño del tablero
        val size = min(width, height).toFloat()
        val accel = size * 1.6f   // sube este valor si la quieres más rápida
        val maxSpeed = size * 0.45f

        vx += tiltY * accel * dt
        vy += tiltX * accel * dt

        // Fricción independiente de los FPS
        val friction = exp(-2f * dt)
        vx = (vx * friction).coerceIn(-maxSpeed, maxSpeed)
        vy = (vy * friction).coerceIn(-maxSpeed, maxSpeed)

        var newX = ballX + vx * dt
        var newY = ballY + vy * dt

        // Wall Collisions
        for (wall in wallsPx) {
            val closestX = newX.coerceIn(wall.left, wall.right)
            val closestY = newY.coerceIn(wall.top, wall.bottom)

            val distX = newX - closestX
            val distY = newY - closestY
            val distSq = distX * distX + distY * distY

            if (distSq < ballRadius * ballRadius && distSq > 0.00001f) {
                val dist = sqrt(distSq)
                val overlap = ballRadius - dist
                val nx = distX / dist
                val ny = distY / dist

                // Push ball out of wall
                newX += nx * overlap
                newY += ny * overlap

                // Bounce/reflect velocity
                val dot = vx * nx + vy * ny
                if (dot < 0) {
                    vx -= 1.4f * dot * nx
                    vy -= 1.4f * dot * ny
                }
            }
        }

        ballX = newX
        ballY = newY

        // Trap Hole Check
        for (hole in holesPx) {
            val distToHole = hypot(ballX - hole.x, ballY - hole.y)
            if (distToHole < hole.radius * 0.75f) {
                resetGame()
                onHoleFellListener?.invoke()
                return
            }
        }

        // Goal Check
        val distToGoal = hypot(ballX - goalPos.x, ballY - goalPos.y)
        if (distToGoal < goalRadius * 0.75f) {
            isWon = true
            vx = 0f
            vy = 0f
            onGoalReachedListener?.invoke()
        }
    }
}