package com.example.shadowninja

import android.app.Activity
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        setContentView(GameView(this))
    }
}

private class GameView(activity: Activity) : View(activity) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val worldWidth = 3100f
    private val groundY = 438f
    private var playerX = 90f
    private var playerY = groundY - 58f
    private var vx = 0f
    private var vy = 0f
    private var cameraX = 0f
    private var facing = 1f
    private var moveLeft = false
    private var moveRight = false
    private var jumping = false
    private var attacking = false
    private var attackTimer = 0f
    private var lastTime = 0L
    private var gameOver = false
    private var won = false
    private var score = 0
    private var health = 3
    private var invulnerable = 0f
    private var elapsed = 0f
    private val coins = mutableListOf(430f, 480f, 530f, 880f, 930f, 1330f, 1380f, 1430f, 1910f, 1960f, 2460f, 2510f)
    private val collected = mutableSetOf<Int>()
    private val enemies = mutableListOf(Enemy(700f), Enemy(1180f), Enemy(1740f), Enemy(2260f), Enemy(2700f))
    private val spikes = listOf(RectF(570f, groundY - 22f, 650f, groundY), RectF(1510f, groundY - 22f, 1600f, groundY), RectF(2070f, groundY - 22f, 2170f, groundY))
    private val platforms = listOf(RectF(350f, 345f, 510f, 365f), RectF(1010f, 330f, 1180f, 350f), RectF(1810f, 340f, 1980f, 360f), RectF(2390f, 320f, 2570f, 340f))

    private data class Enemy(var x: Float, var alive: Boolean = true, var direction: Float = 1f, var phase: Float = 0f)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sx = width / 960f
        val sy = height / 540f
        canvas.save()
        canvas.scale(sx, sy)
        val now = System.nanoTime()
        val dt = if (lastTime == 0L) 0.016f else min(0.033f, (now - lastTime) / 1_000_000_000f)
        lastTime = now
        if (!gameOver && !won) update(dt)
        drawWorld(canvas)
        drawHud(canvas)
        if (gameOver || won) drawEndScreen(canvas)
        canvas.restore()
        postInvalidateOnAnimation()
    }

    private fun update(dt: Float) {
        elapsed += dt
        if (invulnerable > 0f) invulnerable -= dt
        if (attackTimer > 0f) attackTimer -= dt else attacking = false
        val target = when { moveLeft -> -245f; moveRight -> 245f; else -> 0f }
        vx += (target - vx) * min(1f, dt * 10f)
        if (moveLeft) facing = -1f else if (moveRight) facing = 1f
        playerX = (playerX + vx * dt).coerceIn(20f, worldWidth - 70f)
        vy += 1050f * dt
        playerY += vy * dt
        if (playerY + 58f >= groundY) {
            playerY = groundY - 58f
            vy = 0f
            jumping = false
        }
        for (platform in platforms) {
            val playerBottom = playerY + 58f
            if (vy >= 0f && playerX + 34f > platform.left && playerX + 10f < platform.right && playerBottom in (platform.top - 8f)..(platform.top + 18f)) {
                playerY = platform.top - 58f
                vy = 0f
            }
        }
        cameraX = (playerX - 330f).coerceIn(0f, worldWidth - 960f)

        coins.forEachIndexed { index, x ->
            if (index !in collected && kotlin.math.abs(playerX + 22f - x) < 34f && kotlin.math.abs(playerY + 25f - (groundY - 35f)) < 90f) {
                collected.add(index); score += 10
            }
        }
        enemies.forEach { enemy ->
            if (!enemy.alive) return@forEach
            enemy.phase += dt
            enemy.x += enemy.direction * 42f * dt
            if (enemy.x < 620f || enemy.x > worldWidth - 170f) enemy.direction *= -1f
            val close = kotlin.math.abs((playerX + 24f) - enemy.x) < 42f && kotlin.math.abs(playerY - (groundY - 58f)) < 38f
            if (close && attacking && attackTimer > 0f) enemy.alive = false
            else if (close && invulnerable <= 0f) { health--; invulnerable = 1.2f; vx = -facing * 180f; if (health <= 0) gameOver = true }
        }
        if (spikes.any { playerX + 38f > it.left && playerX + 8f < it.right && playerY + 58f > it.top && playerY + 58f < it.bottom + 18f }) {
            if (invulnerable <= 0f) { health--; invulnerable = 1.2f; vy = -390f; if (health <= 0) gameOver = true }
        }
        if (playerX > worldWidth - 130f) won = true
    }

    private fun drawWorld(c: Canvas) {
        c.drawColor(Color.rgb(14, 19, 38))
        // Moon and distant layered mountains
        p.color = Color.rgb(242, 213, 160); c.drawCircle(785f, 92f, 36f, p)
        p.color = Color.rgb(28, 36, 62)
        val far = Path().apply { moveTo(0f, 370f); lineTo(120f, 205f); lineTo(245f, 370f); lineTo(390f, 185f); lineTo(560f, 370f); lineTo(720f, 220f); lineTo(900f, 370f); lineTo(960f, 330f); lineTo(960f, 540f); lineTo(0f, 540f); close() }
        c.drawPath(far, p)
        c.save(); c.translate(-cameraX, 0f)
        p.color = Color.rgb(39, 47, 68); c.drawRect(0f, groundY, worldWidth, 540f, p)
        p.color = Color.rgb(80, 93, 115); c.drawRect(0f, groundY, worldWidth, groundY + 7f, p)
        // Ground markings
        p.color = Color.rgb(54, 63, 84)
        for (x in 0..(worldWidth.toInt() / 120)) c.drawRect(x * 120f + 12f, 468f, x * 120f + 62f, 472f, p)
        platforms.forEach { r ->
            p.color = Color.rgb(76, 83, 105); c.drawRoundRect(r, 5f, 5f, p)
            p.color = Color.rgb(132, 145, 166); c.drawRect(r.left, r.top, r.right, r.top + 5f, p)
        }
        spikes.forEach { r ->
            p.color = Color.rgb(190, 75, 82)
            val path = Path(); var x = r.left
            while (x < r.right) { path.moveTo(x, r.bottom); path.lineTo(x + 13f, r.top); path.lineTo(x + 26f, r.bottom); x += 26f }
            c.drawPath(path, p)
        }
        coins.forEachIndexed { i, x -> if (i !in collected) {
            p.color = Color.rgb(245, 190, 65); c.drawCircle(x, groundY - 35f, 10f, p)
            p.color = Color.rgb(255, 230, 150); c.drawCircle(x - 3f, groundY - 39f, 3f, p)
        } }
        enemies.filter { it.alive }.forEach { drawEnemy(c, it) }
        drawPlayer(c)
        // Goal gate
        p.color = Color.rgb(95, 72, 132); c.drawRoundRect(worldWidth - 105f, 285f, worldWidth - 55f, groundY, 9f, 9f, p)
        p.color = Color.rgb(238, 190, 95); c.drawRect(worldWidth - 95f, 300f, worldWidth - 65f, groundY, p)
        c.restore()
    }

    private fun drawPlayer(c: Canvas) {
        if (invulnerable > 0f && (elapsed * 12f).toInt() % 2 == 0) return
        c.save(); c.translate(playerX - cameraX, playerY)
        p.color = Color.rgb(12, 14, 23); c.drawRoundRect(8f, 12f, 39f, 54f, 10f, 10f, p)
        p.color = Color.rgb(23, 29, 48); c.drawCircle(24f, 12f, 16f, p)
        p.color = Color.rgb(225, 226, 230); c.drawRect(12f, 10f, 36f, 17f, p)
        p.color = Color.rgb(235, 72, 83); c.drawRect(if (facing > 0) 28f else 8f, 13f, if (facing > 0) 39f else 19f, 17f, p)
        p.color = Color.rgb(12, 14, 23); c.drawRect(11f, 48f, 21f, 58f, p); c.drawRect(28f, 48f, 38f, 58f, p)
        p.color = Color.rgb(194, 57, 72); c.drawRect(13f, 29f, 36f, 35f, p)
        if (attacking) { p.color = Color.rgb(220, 230, 245); c.drawRoundRect(if (facing > 0) 38f else -23f, 23f, if (facing > 0) 77f else 16f, 28f, 4f, 4f, p) }
        c.restore()
    }

    private fun drawEnemy(c: Canvas, e: Enemy) {
        val x = e.x - cameraX
        p.color = Color.rgb(125, 55, 73); c.drawRoundRect(x - 17f, groundY - 47f, x + 17f, groundY - 5f, 8f, 8f, p)
        p.color = Color.rgb(25, 20, 34); c.drawCircle(x, groundY - 48f, 15f, p)
        p.color = Color.rgb(255, 170, 95); c.drawCircle(x + 5f * e.direction, groundY - 49f, 3f, p)
    }

    private fun drawHud(c: Canvas) {
        p.color = Color.WHITE; p.textSize = 22f; p.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        c.drawText("SHADOW NINJA", 28f, 38f, p)
        p.textSize = 17f; p.typeface = android.graphics.Typeface.DEFAULT
        c.drawText("COINS  $score", 30f, 66f, p)
        c.drawText("❤  ".repeat(health.coerceAtLeast(0)), 30f, 94f, p)
        // On-screen controls
        drawControl(c, RectF(26f, 435f, 104f, 515f), "◀")
        drawControl(c, RectF(116f, 435f, 194f, 515f), "▶")
        drawControl(c, RectF(770f, 435f, 850f, 515f), "JUMP")
        drawControl(c, RectF(866f, 435f, 944f, 515f), "HIT")
    }

    private fun drawControl(c: Canvas, r: RectF, label: String) {
        p.color = Color.argb(105, 220, 226, 240); c.drawRoundRect(r, 18f, 18f, p)
        p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.textSize = if (label.length > 2) 17f else 34f
        c.drawText(label, r.centerX(), r.centerY() + if (label.length > 2) 6f else 12f, p)
        p.textAlign = Paint.Align.LEFT
    }

    private fun drawEndScreen(c: Canvas) {
        p.color = Color.argb(205, 5, 8, 18); c.drawRect(0f, 0f, 960f, 540f, p)
        p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD); p.textSize = 54f
        c.drawText(if (won) "LEVEL CLEARED!" else "GAME OVER", 480f, 235f, p)
        p.textSize = 22f; p.typeface = android.graphics.Typeface.DEFAULT
        c.drawText("Coins collected: $score", 480f, 280f, p)
        p.color = Color.rgb(245, 190, 65); c.drawRoundRect(365f, 315f, 595f, 375f, 14f, 14f, p)
        p.color = Color.rgb(25, 25, 35); p.textSize = 22f; c.drawText("PLAY AGAIN", 480f, 353f, p)
        p.textAlign = Paint.Align.LEFT
    }

    private fun resetGame() {
        playerX = 90f; playerY = groundY - 58f; vx = 0f; vy = 0f; cameraX = 0f
        health = 3; score = 0; collected.clear(); enemies.forEach { it.alive = true; it.x = when (enemies.indexOf(it)) { 0 -> 700f; 1 -> 1180f; 2 -> 1740f; 3 -> 2260f; else -> 2700f } }
        gameOver = false; won = false; invulnerable = 0f; elapsed = 0f
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x * 960f / width
        val y = event.y * 540f / height
        if (event.action == MotionEvent.ACTION_DOWN && (gameOver || won)) {
            if (x in 340f..620f && y in 295f..395f) resetGame()
            return true
        }
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                moveLeft = x < 110f && y > 405f
                moveRight = x in 110f..205f && y > 405f
                if (x > 745f && y > 405f) {
                    if (x < 860f && !jumping) { vy = -520f; jumping = true }
                    else if (x >= 860f) { attacking = true; attackTimer = 0.28f }
                }
                if (y < 405f && event.action == MotionEvent.ACTION_DOWN) { vy = -520f; jumping = true }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { moveLeft = false; moveRight = false; jumping = false }
        }
        return true
    }
}
