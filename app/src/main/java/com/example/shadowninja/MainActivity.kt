package com.example.shadowninja

import android.app.Activity
import android.os.Bundle
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import android.util.SparseIntArray
import kotlin.math.*

class MainActivity : Activity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        setContentView(ShadowGameView(this))
    }
}

private class ShadowGameView(activity: Activity) : View(activity) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val worldWidth = 3600f
    private val groundY = 440f
    private var px = 100f
    private var py = groundY - 62f
    private var vx = 0f
    private var vy = 0f
    private var camera = 0f
    private var facing = 1f
    private var grounded = true
    private var coyote = 0f
    private var airJumpsRemaining = 1
    private var wallClimbing = false
    private var wallSide = 0f
    private var wallSliding = false
    private var hanging = false
    private var hangWallIndex = -1
    private var hangTimer = 0f
    private var jumpBuffer = 0f
    private var attackTimer = 0f
    private var attackCooldown = 0f
    private var attackSerial = 0
    private var lastHitSerial = -1
    private var hurtTimer = 0f
    private var flashTimer = 0f
    private var elapsed = 0f
    private var lastFrame = 0L
    private var score = 0
    private var health = 5
    private var gameOver = false
    private var won = false
    private var paused = false
    private var moveAxis = 0f
    private var jumpHeld = false
    private var attackHeld = false
    private var dashTimer = 0f
    private var dashCooldown = 0f
    private var checkpointX = 100f
    private var checkpointReached = false
    private var comboWindow = 0f
    private var comboCount = 0
    private val pointers = SparseIntArray()
    private val coins = mutableListOf(
        Coin(430f, 365f), Coin(475f, 330f), Coin(520f, 365f),
        Coin(900f, 370f), Coin(950f, 335f), Coin(1000f, 370f),
        Coin(1460f, 365f), Coin(1510f, 330f), Coin(1560f, 365f),
        Coin(2050f, 370f), Coin(2100f, 335f), Coin(2150f, 370f),
        Coin(2700f, 365f), Coin(2750f, 330f), Coin(2800f, 365f),
        Coin(3240f, 360f), Coin(3290f, 325f)
    )
    private val platforms = listOf(
        RectF(350f, 350f, 570f, 372f), RectF(840f, 350f, 1060f, 372f),
        RectF(1400f, 350f, 1620f, 372f), RectF(1990f, 350f, 2210f, 372f),
        RectF(2640f, 350f, 2860f, 372f), RectF(3180f, 345f, 3370f, 367f)
    )
    // Tall climbable stone/bamboo walls placed between platform sections.
    private val climbWalls = listOf(
        RectF(730f, 225f, 754f, groundY),
        RectF(1270f, 215f, 1294f, groundY),
        RectF(1800f, 220f, 1824f, groundY),
        RectF(2410f, 215f, 2434f, groundY),
        RectF(3060f, 225f, 3084f, groundY)
    )
    private data class MovingPlatform(val rect: RectF, val baseX: Float, val baseY: Float, val range: Float, val speed: Float, val phase: Float)
    private val movingPlatforms = listOf(
        MovingPlatform(RectF(1080f, 300f, 1210f, 318f), 1080f, 300f, 65f, 1.25f, 0f),
        MovingPlatform(RectF(2220f, 285f, 2350f, 303f), 2220f, 285f, 80f, 1.05f, 1.7f),
        MovingPlatform(RectF(2860f, 305f, 2990f, 323f), 2860f, 305f, 70f, 1.4f, 3.1f)
    )
    private val spikes = listOf(
        RectF(620f, groundY - 25f, 715f, groundY),
        RectF(1160f, groundY - 25f, 1260f, groundY),
        RectF(1690f, groundY - 25f, 1790f, groundY),
        RectF(2290f, groundY - 25f, 2390f, groundY),
        RectF(2940f, groundY - 25f, 3040f, groundY)
    )
    private val enemies = mutableListOf(
        Enemy(760f, 710f, 820f), Enemy(1320f, 1280f, 1360f),
        Enemy(1850f, 1810f, 1900f), Enemy(2470f, 2420f, 2520f),
        Enemy(3090f, 3050f, 3150f)
    )
    private val particles = mutableListOf<Particle>()
    private val stars = List(75) { Star((it * 137f % 960f), (it * 71f % 245f), 0.8f + (it % 5) * .35f) }

    private data class Coin(val x: Float, val y: Float, var taken: Boolean = false, var phase: Float = 0f)
    private data class Enemy(var x: Float, val minX: Float, val maxX: Float, var dir: Float = 1f, var alive: Boolean = true, var hp: Int = 2, var hurt: Float = 0f)
    private data class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val color: Int, val size: Float)
    private data class Star(val x: Float, val y: Float, val size: Float)

    companion object {
        private const val LEFT = 1
        private const val RIGHT = 2
        private const val JUMP = 3
        private const val ATTACK = 4
        private const val DASH = 5
        private const val PAUSE = 6
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sx = width / 960f
        val sy = height / 540f
        canvas.save()
        canvas.scale(sx, sy)
        val now = System.nanoTime()
        val dt = if (lastFrame == 0L) 0.016f else ((now - lastFrame) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
        lastFrame = now
        if (!gameOver && !won && !paused) update(dt)
        drawBackground(canvas)
        canvas.save()
        canvas.translate(-camera, 0f)
        drawScenery(canvas)
        drawWorld(canvas)
        drawParticles(canvas, worldSpace = true)
        canvas.restore()
        drawHud(canvas)
        drawControls(canvas)
        if (paused || gameOver || won) drawOverlay(canvas)
        canvas.restore()
        postInvalidateOnAnimation()
    }

    private fun update(dt: Float) {
        elapsed += dt
        movingPlatforms.forEach { mp ->
            val previousLeft = mp.rect.left
            val nextLeft = mp.baseX + sin(elapsed * mp.speed + mp.phase) * mp.range
            mp.rect.offsetTo(nextLeft, mp.baseY + sin(elapsed * mp.speed * 1.35f + mp.phase) * 13f)
            if (grounded && px + 42f > previousLeft && px + 8f < previousLeft + mp.rect.width() && abs((py + 62f) - mp.rect.top) < 3f) {
                px += nextLeft - previousLeft
            }
        }
        attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)
        attackTimer = (attackTimer - dt).coerceAtLeast(0f)
        dashTimer = (dashTimer - dt).coerceAtLeast(0f)
        dashCooldown = (dashCooldown - dt).coerceAtLeast(0f)
        comboWindow = (comboWindow - dt).coerceAtLeast(0f)
        if (comboWindow <= 0f) comboCount = 0
        hurtTimer = (hurtTimer - dt).coerceAtLeast(0f)
        flashTimer = (flashTimer - dt).coerceAtLeast(0f)
        coyote = if (grounded) 0.11f else (coyote - dt).coerceAtLeast(0f)
        jumpBuffer = (jumpBuffer - dt).coerceAtLeast(0f)

        val targetSpeed = moveAxis * 310f
        val acceleration = if (grounded) 15f else 8f
        if (dashTimer > 0f) {
            vx = facing * 690f
        } else {
            vx += (targetSpeed - vx) * (1f - exp(-acceleration * dt))
            if (abs(moveAxis) < .01f && grounded) vx *= .84f
        }
        if (abs(vx) > 8f) facing = if (vx > 0f) 1f else -1f

        if (jumpBuffer > 0f) {
            when {
                wallClimbing -> {
                    // Kick away from the wall and upward.
                    vx = -wallSide * 330f
                    vy = -575f
                    facing = -wallSide
                    wallClimbing = false
                    wallSide = 0f
                    airJumpsRemaining = 1
                    jumpBuffer = 0f
                    burst(px + 25f, py + 42f, 13, Color.rgb(150, 215, 235))
                }
                grounded || coyote > 0f -> {
                    vy = -560f
                    grounded = false
                    coyote = 0f
                    airJumpsRemaining = 1
                    jumpBuffer = 0f
                    burst(px + 25f, py + 58f, 9, Color.rgb(180, 190, 210))
                }
                airJumpsRemaining > 0 -> {
                    // One mid-air jump per time airborne.
                    vy = -525f
                    airJumpsRemaining--
                    jumpBuffer = 0f
                    burst(px + 25f, py + 58f, 12, Color.rgb(135, 205, 245))
                }
            }
        }
        if (!jumpHeld && vy < -180f) vy *= .94f

        val oldBottom = py + 62f
        val oldX = px
        val previousGrounded = grounded
        wallSliding = false
        if (hanging) {
            vx = 0f
            vy = 0f
            hangTimer += dt
            if (jumpBuffer > 0f) {
                // Pull up onto the ledge.
                val wall = climbWalls.getOrNull(hangWallIndex)
                if (wall != null) {
                    px = if (wallSide > 0f) wall.right + 2f else wall.left - 50f
                    py = wall.top - 62f
                    vy = -120f
                }
                hanging = false
                wallClimbing = false
                airJumpsRemaining = 1
                jumpBuffer = 0f
            } else if (moveAxis * wallSide < -0.2f || hangTimer > 2.8f) {
                hanging = false
                vy = 90f
            }
        }
        val proposedX = (px + vx * dt).coerceIn(20f, worldWidth - 80f)
        // Solid side collision against climbable walls.
        var blockedByWall = false
        for (wall in climbWalls) {
            val verticalOverlap = py + 58f > wall.top && py + 8f < wall.bottom
            val movingRightIntoWall = vx > 0f && px + 42f <= wall.left && proposedX + 42f > wall.left
            val movingLeftIntoWall = vx < 0f && px + 8f >= wall.right && proposedX + 8f < wall.right
            if (verticalOverlap && movingRightIntoWall) {
                px = wall.left - 42f
                blockedByWall = true
                wallSide = 1f
                break
            } else if (verticalOverlap && movingLeftIntoWall) {
                px = wall.right - 8f
                blockedByWall = true
                wallSide = -1f
                break
            }
        }
        if (!blockedByWall) px = proposedX

        vy = (vy + 1320f * dt).coerceAtMost(900f)
        py += vy * dt
        grounded = false
        wallClimbing = false
        if (blockedByWall && !previousGrounded && !hanging) {
            if (moveAxis * wallSide > 0.15f && vy > 0f) {
                // Hold toward a climbable surface to climb slowly upward.
                wallClimbing = true
                vy = -155f
                py += vy * dt
            } else if (vy > 0f) {
                // Briefly slide down a contacted wall instead of dropping at full speed.
                wallSliding = true
                vy = min(vy, 115f)
            }
            // Catch the lip when the ninja reaches the top while holding toward it.
            val wallIndex = climbWalls.indexOfFirst { wall ->
                abs((if (wallSide > 0f) wall.left - (px + 42f) else wall.right - (px + 8f))) < 3f &&
                    py + 8f < wall.top + 24f && py + 58f > wall.top - 8f
            }
            if (wallIndex >= 0 && moveAxis * wallSide > 0.15f && vy >= 0f) {
                hanging = true
                hangWallIndex = wallIndex
                hangTimer = 0f
                wallClimbing = false
                vy = 0f
                py = climbWalls[wallIndex].top - 28f
            }
            burst(px + if (wallSide > 0f) 42f else 8f, py + 48f, 1, Color.rgb(135, 185, 180))
        }

        if (py + 62f >= groundY) {
            py = groundY - 62f
            vy = 0f
            grounded = true
            airJumpsRemaining = 1
            wallClimbing = false
        }
        for (platform in platforms) {
            val newBottom = py + 62f
            val overlaps = px + 42f > platform.left && px + 8f < platform.right
            if (vy >= 0f && oldBottom <= platform.top + 8f && newBottom >= platform.top && overlaps) {
                py = platform.top - 62f
                vy = 0f
                grounded = true
                airJumpsRemaining = 1
                wallClimbing = false
            }
        }
        movingPlatforms.forEach { mp ->
            val top = mp.rect.top
            val overlaps = px + 42f > mp.rect.left && px + 8f < mp.rect.right
            if (vy >= 0f && oldBottom <= top + 8f && py + 62f >= top && overlaps) {
                py = top - 62f
                vy = 0f
                grounded = true
                airJumpsRemaining = 1
                wallClimbing = false
            }
        }
        if (grounded) {
            coyote = .11f
            airJumpsRemaining = 1
        }

        camera = (px - 340f).coerceIn(0f, worldWidth - 960f)

        coins.forEach { coin ->
            coin.phase += dt * 4f
            if (!coin.taken && abs(px + 25f - coin.x) < 34f && abs(py + 30f - coin.y) < 44f) {
                coin.taken = true
                score += 10
                burst(coin.x, coin.y, 12, Color.rgb(255, 202, 78))
            }
        }

        if (attackHeld && attackCooldown <= 0f) startAttack()
        if (attackTimer > 0f) {
            enemies.forEach { enemy ->
                if (!enemy.alive || enemy.hurt > 0f || lastHitSerial == attackSerial) return@forEach
                val playerCenterX = px + 25f
                val playerCenterY = py + 31f
                val enemyCenterY = groundY - 34f
                val dx = (enemy.x - playerCenterX) * facing
                val dy = abs(playerCenterY - enemyCenterY)
                // A generous, directional sword arc also works while jumping.
                if (dx in 4f..112f && dy < 82f) {
                    enemy.hp--
                    enemy.hurt = .30f
                    comboCount = if (comboWindow > 0f) comboCount + 1 else 1
                    comboWindow = 1.15f
                    enemy.dir = facing
                    enemy.x += facing * 22f
                    lastHitSerial = attackSerial
                    burst(enemy.x, groundY - 38f, 10, Color.rgb(255, 218, 150))
                    if (enemy.hp <= 0) {
                        enemy.alive = false
                        score += 50 + (comboCount.coerceAtMost(5) * 5)
                        burst(enemy.x, groundY - 38f, 22, Color.rgb(235, 91, 102))
                    }
                }
            }
        }

        enemies.forEach { enemy ->
            if (!enemy.alive) return@forEach
            enemy.hurt = (enemy.hurt - dt).coerceAtLeast(0f)
            val distanceToPlayer = px + 25f - enemy.x
            val alert = abs(distanceToPlayer) < 230f
            if (enemy.hurt <= 0f) {
                if (alert) {
                    // Notice, face and pursue the player, but stay within the patrol zone.
                    enemy.dir = if (distanceToPlayer >= 0f) 1f else -1f
                    enemy.x = (enemy.x + enemy.dir * 78f * dt).coerceIn(enemy.minX, enemy.maxX)
                } else {
                    enemy.x += enemy.dir * 58f * dt
                    if (enemy.x < enemy.minX) { enemy.x = enemy.minX; enemy.dir = 1f }
                    if (enemy.x > enemy.maxX) { enemy.x = enemy.maxX; enemy.dir = -1f }
                }
            }
            val closeX = abs((px + 25f) - enemy.x) < 43f
            val closeY = abs((py + 35f) - (groundY - 34f)) < 48f
            if (closeX && closeY && hurtTimer <= 0f && dashTimer <= 0f) damagePlayer(enemy.x)
        }

        val hitSpike = spikes.any { s ->
            px + 39f > s.left && px + 11f < s.right && py + 62f > s.top + 3f && py + 62f < s.bottom + 8f
        }
        if (hitSpike && hurtTimer <= 0f && dashTimer <= 0f) damagePlayer(px)
        if (!checkpointReached && px >= 1780f) {
            checkpointReached = true
            checkpointX = 1800f
            burst(checkpointX, groundY - 36f, 22, Color.rgb(116, 224, 190))
        }
        updateParticles(dt)
        if (px > worldWidth - 115f) won = true
        if (py > 620f) { health = 0; gameOver = true }
    }

    private fun startDash() {
        if (dashCooldown > 0f) return
        dashTimer = .20f
        dashCooldown = .85f
        hurtTimer = max(hurtTimer, .20f)
        burst(px + 25f, py + 34f, 14, Color.rgb(115, 205, 230))
    }

    private fun startAttack() {
        attackTimer = .30f
        attackCooldown = .42f
        attackSerial++
        lastHitSerial = -1
        burst(px + if (facing > 0) 70f else -20f, py + 32f, 5, Color.rgb(195, 220, 255))
    }

    private fun damagePlayer(sourceX: Float) {
        health--
        hurtTimer = 1.05f
        flashTimer = .22f
        vx = if (px < sourceX) -260f else 260f
        vy = -245f
        grounded = false
        burst(px + 24f, py + 32f, 12, Color.rgb(240, 95, 105))
        if (health <= 0) {
            if (checkpointReached) {
                health = 3
                px = checkpointX
                py = groundY - 62f
                vx = 0f
                vy = 0f
                camera = (px - 340f).coerceIn(0f, worldWidth - 960f)
                hurtTimer = 1.4f
                health = 3
            } else {
                gameOver = true
            }
        }
    }

    private fun burst(x: Float, y: Float, count: Int, color: Int) {
        repeat(count) {
            val angle = Math.random().toFloat() * (Math.PI * 2).toFloat()
            val speed = 35f + Math.random().toFloat() * 145f
            particles.add(Particle(x, y, cos(angle) * speed, sin(angle) * speed, .28f + Math.random().toFloat() * .48f, color, 2f + Math.random().toFloat() * 4f))
        }
    }

    private fun updateParticles(dt: Float) {
        val iterator = particles.iterator()
        while (iterator.hasNext()) {
            val part = iterator.next()
            part.life -= dt
            part.x += part.vx * dt
            part.y += part.vy * dt
            part.vy += 180f * dt
            if (part.life <= 0f) iterator.remove()
        }
        if (particles.size > 220) repeat(particles.size - 220) { particles.removeAt(0) }
    }

    private fun drawBackground(c: Canvas) {
        paint.shader = LinearGradient(0f, 0f, 0f, 540f, intArrayOf(Color.rgb(8, 13, 30), Color.rgb(23, 31, 57), Color.rgb(48, 43, 66)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 960f, 540f, paint)
        paint.shader = null
        stars.forEach {
            paint.color = Color.argb((105 + 90 * (0.5 + 0.5 * sin(elapsed * 1.3 + it.x)).toInt()).coerceIn(70, 190), 220, 226, 245)
            c.drawCircle(it.x, it.y, it.size, paint)
        }
        paint.color = Color.rgb(232, 214, 177)
        c.drawCircle(785f, 105f, 43f, paint)
        paint.color = Color.argb(38, 15, 20, 40)
        c.drawCircle(800f, 91f, 39f, paint)
        drawMountainLayer(c, .12f, 325f, Color.rgb(28, 37, 62), 90f)
        drawMountainLayer(c, .23f, 375f, Color.rgb(20, 29, 49), 65f)
        // Distant pine silhouettes
        for (i in 0..13) {
            val x = (i * 105f - camera * .34f % 105f)
            drawPine(c, x, 430f, .65f, Color.rgb(16, 27, 43))
        }
    }

    private fun drawMountainLayer(c: Canvas, parallax: Float, base: Float, color: Int, height: Float) {
        val shift = camera * parallax % 420f
        paint.color = color
        val path = Path()
        path.moveTo(-420f - shift, base)
        var x = -420f - shift
        var index = 0
        while (x < 1380f) {
            val peak = base - height * (0.55f + ((index * 37) % 45) / 100f)
            path.lineTo(x + 100f, peak)
            path.lineTo(x + 210f, base)
            x += 210f
            index++
        }
        path.lineTo(1380f, 540f); path.lineTo(-420f, 540f); path.close()
        c.drawPath(path, paint)
    }

    private fun drawPine(c: Canvas, x: Float, base: Float, scale: Float, color: Int) {
        paint.color = color
        val h = 100f * scale
        c.drawRect(x - 4f * scale, base - h * .35f, x + 4f * scale, base, paint)
        for (i in 0..2) {
            val y = base - h + i * h * .27f
            val path = Path().apply { moveTo(x, y); lineTo(x - 27f * scale, y + 42f * scale); lineTo(x + 27f * scale, y + 42f * scale); close() }
            c.drawPath(path, paint)
        }
    }

    private fun drawScenery(c: Canvas) {
        // Bamboo trunks and leaves
        for (i in 0..17) {
            val x = i * 225f + 75f
            paint.color = Color.rgb(22, 54, 55)
            c.drawRoundRect(x, 195f, x + 9f, groundY + 4f, 4f, 4f, paint)
            paint.color = Color.rgb(51, 91, 75)
            for (j in 0..3) c.drawRect(x - 3f, 240f + j * 48f, x + 12f, 243f + j * 48f, paint)
            paint.color = Color.rgb(42, 91, 70)
            for (j in 0..2) {
                val yy = 215f + j * 55f
                val leaf = Path().apply { moveTo(x + 3f, yy); quadTo(x + 40f, yy - 28f, x + 61f, yy - 15f); quadTo(x + 32f, yy + 2f, x + 3f, yy); close() }
                c.drawPath(leaf, paint)
            }
        }
        // Warm lanterns
        for (i in 0..7) {
            val x = 260f + i * 470f
            paint.color = Color.rgb(56, 47, 51)
            c.drawRect(x + 18f, 205f, x + 22f, 275f, paint)
            paint.color = Color.argb(55, 255, 173, 83)
            c.drawCircle(x + 20f, 290f, 31f, paint)
            paint.color = Color.rgb(105, 55, 48)
            c.drawRoundRect(x, 276f, x + 40f, 316f, 7f, 7f, paint)
            paint.color = Color.rgb(255, 190, 100)
            c.drawRoundRect(x + 5f, 281f, x + 35f, 311f, 5f, 5f, paint)
            paint.color = Color.argb(110, 255, 237, 181)
            c.drawRect(x + 10f, 284f, x + 15f, 307f, paint)
        }
        // Foreground grass tufts
        paint.color = Color.rgb(30, 69, 55)
        for (i in 0..95) {
            val x = i * 39f
            val h = 8f + (i % 5) * 3f
            val path = Path().apply { moveTo(x, groundY + 3f); lineTo(x - 4f, groundY - h); lineTo(x + 2f, groundY + 3f); lineTo(x + 8f, groundY - h * .7f); close() }
            c.drawPath(path, paint)
        }
    }

    private fun drawWorld(c: Canvas) {
        // Animated moving platforms.
        movingPlatforms.forEach { mp ->
            paint.color = Color.rgb(27, 39, 54)
            c.drawRoundRect(mp.rect, 7f, 7f, paint)
            paint.color = Color.rgb(115, 173, 157)
            c.drawRoundRect(mp.rect.left, mp.rect.top, mp.rect.right, mp.rect.top + 5f, 4f, 4f, paint)
            paint.color = Color.argb(90, 130, 205, 190)
            c.drawRect(mp.rect.left + 12f, mp.rect.bottom - 4f, mp.rect.right - 12f, mp.rect.bottom - 1f, paint)
        }
        // Climbable wall silhouettes with highlighted grip edges.
        climbWalls.forEach { wall ->
            paint.color = Color.rgb(38, 52, 58)
            c.drawRoundRect(wall, 5f, 5f, paint)
            paint.color = Color.rgb(82, 116, 104)
            c.drawRect(wall.left, wall.top, wall.left + 4f, wall.bottom, paint)
            paint.color = Color.rgb(23, 35, 43)
            for (y in wall.top.toInt()..wall.bottom.toInt() step 28) {
                c.drawLine(wall.left + 5f, y.toFloat(), wall.right - 4f, y + 8f, paint)
            }
            paint.color = Color.rgb(116, 139, 119)
            c.drawRect(wall.left + 5f, wall.top + 12f, wall.right - 5f, wall.top + 16f, paint)
        }
        // Ground base with subtle texture
        paint.shader = LinearGradient(0f, groundY, 0f, 540f, Color.rgb(37, 43, 55), Color.rgb(15, 22, 32), Shader.TileMode.CLAMP)
        c.drawRect(0f, groundY, worldWidth, 540f, paint)
        paint.shader = null
        paint.color = Color.rgb(80, 103, 91)
        c.drawRect(0f, groundY, worldWidth, groundY + 7f, paint)
        paint.color = Color.rgb(116, 137, 112)
        c.drawRect(0f, groundY, worldWidth, groundY + 2f, paint)
        paint.color = Color.rgb(58, 66, 73)
        for (i in 0..75) {
            val x = i * 49f
            c.drawLine(x, 470f + (i % 4) * 13f, x + 17f, 469f + (i % 4) * 13f, paint)
        }
        platforms.forEach { r ->
            paint.color = Color.rgb(47, 57, 67); c.drawRoundRect(r, 5f, 5f, paint)
            paint.color = Color.rgb(105, 124, 105); c.drawRect(r.left, r.top, r.right, r.top + 5f, paint)
            paint.color = Color.rgb(29, 38, 48)
            for (x in r.left.toInt()..r.right.toInt() step 34) c.drawRect(x.toFloat(), r.top + 8f, x + 2f, r.bottom - 3f, paint)
            paint.color = Color.rgb(137, 139, 115)
            c.drawLine(r.left + 8f, r.top + 10f, r.left + 27f, r.top + 10f, paint)
        }
        spikes.forEach { r ->
            for (x in r.left.toInt()..r.right.toInt() step 24) {
                val path = Path().apply { moveTo(x.toFloat(), r.bottom); lineTo(x + 12f, r.top); lineTo(x + 24f, r.bottom); close() }
                paint.color = Color.rgb(125, 132, 143); c.drawPath(path, paint)
                paint.color = Color.rgb(204, 211, 217)
                c.drawLine(x + 12f, r.top, x + 7f, r.top + 12f, paint)
            }
        }
        coins.filter { !it.taken }.forEach { coin ->
            val bob = sin(coin.phase) * 4f
            paint.color = Color.argb(55, 255, 195, 72); c.drawCircle(coin.x, coin.y + bob, 17f, paint)
            paint.color = Color.rgb(232, 167, 54); c.drawCircle(coin.x, coin.y + bob, 9f, paint)
            paint.color = Color.rgb(255, 226, 139); c.drawCircle(coin.x - 2f, coin.y - 3f + bob, 3f, paint)
        }
        enemies.filter { it.alive }.forEach { drawEnemy(c, it) }
        drawPlayer(c)
        // Checkpoint shrine.
        if (checkpointReached) {
            val cx = 1800f
            paint.color = Color.rgb(74, 48, 58)
            c.drawRect(cx - 3f, 340f, cx + 3f, groundY, paint)
            paint.color = Color.argb(65, 100, 245, 200)
            c.drawCircle(cx, 320f, 38f + sin(elapsed * 3f) * 4f, paint)
            paint.color = Color.rgb(124, 226, 190)
            c.drawCircle(cx, 320f, 7f, paint)
        }
        // Torii gate marks the end of the stage
        val gx = worldWidth - 155f
        paint.color = Color.rgb(87, 39, 48)
        c.drawRect(gx, 270f, gx + 16f, groundY, paint)
        c.drawRect(gx + 108f, 270f, gx + 124f, groundY, paint)
        c.drawRect(gx - 13f, 265f, gx + 137f, 280f, paint)
        c.drawRect(gx - 25f, 250f, gx + 149f, 264f, paint)
        paint.color = Color.argb(65, 255, 184, 100)
        c.drawCircle(gx + 62f, 335f, 50f, paint)
        paint.color = Color.rgb(244, 192, 105)
        c.drawText("EXIT", gx + 43f, 325f, textPaint(15f))
    }

    private fun textPaint(size: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = size; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }

    private fun drawEnemy(c: Canvas, e: Enemy) {
        val x = e.x
        val y = groundY - 34f
        paint.color = Color.argb(65, 0, 0, 0); c.drawOval(x - 22f, groundY - 5f, x + 22f, groundY + 3f, paint)
        paint.color = if (e.hurt > 0f) Color.WHITE else Color.rgb(119, 48, 62)
        c.drawRoundRect(x - 16f, y - 19f, x + 16f, y + 21f, 8f, 8f, paint)
        paint.color = Color.rgb(39, 27, 42); c.drawCircle(x, y - 21f, 15f, paint)
        paint.color = Color.rgb(225, 177, 139); c.drawRect(x - 10f, y - 23f, x + 12f, y - 17f, paint)
        paint.color = Color.rgb(255, 106, 101); c.drawCircle(x + 6f * e.dir, y - 21f, 2.5f, paint)
        paint.color = Color.rgb(44, 30, 42); c.drawRect(x - 14f, y + 15f, x - 4f, y + 29f, paint); c.drawRect(x + 4f, y + 15f, x + 14f, y + 29f, paint)
        if (e.hp == 1) {
            paint.color = Color.rgb(224, 83, 86); c.drawRect(x - 17f, y - 43f, x + 17f, y - 39f, paint)
        }
    }

    private fun drawPlayer(c: Canvas) {
        if (hurtTimer > 0f && (elapsed * 16f).toInt() % 2 == 0) return
        val run = abs(vx) > 30f && grounded
        val bob = if (grounded) if (run) sin(elapsed * 17f) * 2.5f else sin(elapsed * 3f) * 1f else 0f
        c.save()
        c.translate(px + 25f, py + 31f + bob)
        c.scale(facing, 1f)
        paint.color = Color.argb(75, 0, 0, 0); c.drawOval(-23f, 28f, 23f, 36f, paint)
        // trailing scarf
        paint.color = Color.rgb(164, 43, 59)
        val scarf = Path().apply { moveTo(-7f, -16f); quadTo(-31f, -22f - sin(elapsed * 9f) * 5f, -43f, -5f); quadTo(-24f, -8f, -7f, -9f); close() }
        c.drawPath(scarf, paint)
        // legs
        paint.color = Color.rgb(13, 18, 29)
        val stride = if (run) sin(elapsed * 17f) * 8f else 0f
        c.save(); c.rotate(stride, -8f, 17f); c.drawRoundRect(-17f, 12f, -5f, 32f, 5f, 5f, paint); c.restore()
        c.save(); c.rotate(-stride, 8f, 17f); c.drawRoundRect(5f, 12f, 17f, 32f, 5f, 5f, paint); c.restore()
        // torso and belt
        paint.color = Color.rgb(20, 27, 42); c.drawRoundRect(-17f, -15f, 17f, 20f, 9f, 9f, paint)
        paint.color = Color.rgb(164, 43, 59); c.drawRect(-16f, 5f, 16f, 10f, paint)
        paint.color = Color.rgb(224, 185, 112); c.drawCircle(0f, 7f, 3f, paint)
        // head wrap and face
        paint.color = Color.rgb(18, 24, 39); c.drawCircle(0f, -23f, 17f, paint)
        paint.color = Color.rgb(217, 218, 216); c.drawRoundRect(-13f, -27f, 14f, -18f, 4f, 4f, paint)
        paint.color = Color.rgb(164, 43, 59); c.drawRect(-15f, -31f, 15f, -26f, paint)
        paint.color = Color.WHITE; c.drawCircle(7f, -23f, 2f, paint)
        // sword hilt and blade
        if (attackTimer > 0f) {
            paint.color = Color.rgb(229, 237, 247)
            val blade = Path().apply { moveTo(8f, -2f); lineTo(79f, -39f); lineTo(73f, -27f); lineTo(12f, 4f); close() }
            c.drawPath(blade, paint)
            paint.color = Color.rgb(255, 246, 205); paint.strokeWidth = 2.5f
            c.drawLine(12f, 1f, 79f, -39f, paint)
            paint.color = Color.argb(150, 155, 218, 255)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            c.drawArc(RectF(13f, -58f, 112f, 40f), 205f, 105f, false, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(164, 43, 59); c.drawRoundRect(2f, -3f, 18f, 2f, 2f, 2f, paint)
        } else {
            paint.color = Color.rgb(190, 198, 211); c.drawRoundRect(10f, -2f, 35f, 1f, 2f, 2f, paint)
        }
        c.restore()
    }

    private fun drawParticles(c: Canvas, worldSpace: Boolean) {
        particles.forEach {
            paint.color = Color.argb((255f * (it.life / .75f).coerceIn(0f, 1f)).toInt(), Color.red(it.color), Color.green(it.color), Color.blue(it.color))
            c.drawCircle(it.x, it.y, it.size, paint)
        }
    }

    private fun drawHud(c: Canvas) {
        paint.color = Color.argb(185, 8, 13, 25)
        c.drawRoundRect(20f, 17f, 270f, 105f, 17f, 17f, paint)
        paint.color = Color.rgb(225, 185, 115)
        c.drawRoundRect(20f, 17f, 25f, 105f, 3f, 3f, paint)
        paint.color = Color.WHITE; paint.textSize = 20f; paint.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        c.drawText("SHADOW NINJA", 40f, 43f, paint)
        paint.color = Color.rgb(242, 194, 92); paint.textSize = 17f
        c.drawText("◈  $score", 41f, 72f, paint)
        for (i in 0 until 5) {
            paint.color = if (i < health) Color.rgb(220, 75, 86) else Color.rgb(75, 65, 77)
            drawHeart(c, 145f + i * 22f, 59f, 8f)
        }
        // Progress line
        paint.color = Color.argb(100, 255, 255, 255); c.drawRoundRect(310f, 25f, 650f, 31f, 4f, 4f, paint)
        paint.color = Color.rgb(225, 185, 115); c.drawRoundRect(310f, 25f, 310f + 340f * (px / worldWidth), 31f, 4f, 4f, paint)
        paint.color = Color.argb(210, 245, 236, 218); paint.textSize = 12f; paint.textAlign = Paint.Align.CENTER
        c.drawText("CHAPTER I  •  FOREST OF WHISPERS", 480f, 19f, paint)
        if (hanging) {
            paint.color = Color.rgb(255, 214, 145)
            paint.textSize = 14f
            c.drawText("LEDGE HANG  •  JUMP TO CLIMB UP", 480f, 98f, paint)
        } else if (wallSliding) {
            paint.color = Color.rgb(151, 221, 216)
            paint.textSize = 14f
            c.drawText("WALL SLIDE", 480f, 98f, paint)
        } else if (wallClimbing) {
            paint.color = Color.rgb(151, 221, 216)
            paint.textSize = 14f
            c.drawText("WALL CLIMB", 480f, 98f, paint)
        } else if (!grounded && airJumpsRemaining == 1) {
            paint.color = Color.rgb(151, 221, 216)
            paint.textSize = 12f
            c.drawText("DOUBLE JUMP READY", 480f, 98f, paint)
        }
        paint.textAlign = Paint.Align.LEFT
        if (comboWindow > 0f && comboCount > 1) {
            paint.color = Color.rgb(255, 216, 130)
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 18f
            c.drawText("${comboCount} HIT COMBO", 480f, 78f, paint)
            paint.textAlign = Paint.Align.LEFT
        }
        // pause icon
        paint.color = Color.argb(185, 8, 13, 25); c.drawRoundRect(902f, 18f, 944f, 60f, 11f, 11f, paint)
        paint.color = Color.WHITE; c.drawRect(915f, 29f, 920f, 49f, paint); c.drawRect(926f, 29f, 931f, 49f, paint)
    }

    private fun drawHeart(c: Canvas, x: Float, y: Float, s: Float) {
        val path = Path().apply {
            moveTo(x, y + s); cubicTo(x - 2f*s, y + s/2, x - 2f*s, y - s/2, x - s, y - s/2)
            cubicTo(x - 2*s, y - 2*s, x - s/2, y - 2*s, x, y - s)
            cubicTo(x + s/2, y - 2*s, x + 2*s, y - 2*s, x + s, y - s/2)
            cubicTo(x + 2*s, y - s/2, x + 2*s, y + s/2, x, y + s)
        }
        c.drawPath(path, paint)
    }

    private fun drawControls(c: Canvas) {
        drawButton(c, RectF(24f, 438f, 104f, 518f), "‹", pointers.indexOfValue(LEFT) >= 0)
        drawButton(c, RectF(112f, 438f, 192f, 518f), "›", pointers.indexOfValue(RIGHT) >= 0)
        drawButton(c, RectF(670f, 438f, 750f, 518f), "DASH", dashTimer > 0f)
        drawButton(c, RectF(758f, 438f, 844f, 518f), if (wallClimbing) "CLIMB" else "JUMP", pointers.indexOfValue(JUMP) >= 0)
        drawButton(c, RectF(854f, 438f, 940f, 518f), "SLASH", pointers.indexOfValue(ATTACK) >= 0)
        if (dashCooldown > 0f) {
            paint.color = Color.argb(180, 8, 13, 25)
            c.drawRoundRect(670f, 522f, 750f, 527f, 3f, 3f, paint)
            paint.color = Color.rgb(110, 204, 224)
            c.drawRoundRect(670f, 522f, 670f + 80f * (1f - dashCooldown / .85f), 527f, 3f, 3f, paint)
        }
    }

    private fun drawButton(c: Canvas, r: RectF, label: String, active: Boolean) {
        paint.color = if (active) Color.argb(190, 169, 65, 76) else Color.argb(135, 9, 15, 29)
        c.drawRoundRect(r, 19f, 19f, paint)
        paint.color = if (active) Color.rgb(255, 218, 177) else Color.argb(175, 210, 218, 231)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.6f
        c.drawRoundRect(r, 19f, 19f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE; paint.textAlign = Paint.Align.CENTER
        paint.textSize = if (label.length > 2) 15f else 38f
        paint.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        c.drawText(label, r.centerX(), r.centerY() + if (label.length > 2) 5f else 13f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun drawOverlay(c: Canvas) {
        paint.color = Color.argb(210, 4, 8, 18); c.drawRect(0f, 0f, 960f, 540f, paint)
        paint.color = Color.rgb(228, 190, 119); c.drawRoundRect(255f, 130f, 705f, 410f, 24f, 24f, paint)
        paint.color = Color.rgb(17, 23, 39); c.drawRoundRect(261f, 136f, 699f, 404f, 20f, 20f, paint)
        paint.color = Color.WHITE; paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); paint.textSize = 42f
        c.drawText(if (won) "STAGE CLEARED" else if (gameOver) "THE SHADOW FADES" else "PAUSED", 480f, 220f, paint)
        paint.textSize = 19f; paint.typeface = Typeface.DEFAULT
        c.drawText("Score  $score", 480f, 260f, paint)
        paint.color = Color.rgb(190, 65, 75); c.drawRoundRect(365f, 300f, 595f, 357f, 13f, 13f, paint)
        paint.color = Color.WHITE; paint.textSize = 20f
        c.drawText(if (paused && !gameOver && !won) "RESUME" else "PLAY AGAIN", 480f, 336f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun resetGame() {
        px = 100f; py = groundY - 62f; vx = 0f; vy = 0f; camera = 0f
        facing = 1f; grounded = true; score = 0; health = 5
        airJumpsRemaining = 1; wallClimbing = false; wallSide = 0f
        wallSliding = false; hanging = false; hangWallIndex = -1; hangTimer = 0f
        checkpointX = 100f; checkpointReached = false
        dashTimer = 0f; dashCooldown = 0f; comboWindow = 0f; comboCount = 0
        coins.forEach { it.taken = false; it.phase = 0f }
        enemies.forEachIndexed { i, e ->
            e.alive = true; e.hp = 2; e.hurt = 0f; e.dir = 1f
            e.x = listOf(760f, 1320f, 1850f, 2470f, 3090f)[i]
        }
        particles.clear(); attackTimer = 0f; attackCooldown = 0f; hurtTimer = 0f
        gameOver = false; won = false; paused = false; pointers.clear(); refreshControls()
    }

    private fun refreshControls() {
        moveAxis = 0f
        for (i in 0 until pointers.size()) {
            when (pointers.valueAt(i)) {
                LEFT -> moveAxis -= 1f
                RIGHT -> moveAxis += 1f
            }
        }
        moveAxis = moveAxis.coerceIn(-1f, 1f)
        jumpHeld = pointers.indexOfValue(JUMP) >= 0
        attackHeld = pointers.indexOfValue(ATTACK) >= 0
    }

    private fun controlAt(x: Float, y: Float): Int {
        if (y < 75f && x > 890f) return PAUSE
        if (y < 400f) return JUMP
        return when {
            x < 108f -> LEFT
            x < 205f -> RIGHT
            x >= 850f -> ATTACK
            x >= 750f -> JUMP
            x >= 660f -> DASH
            else -> 0
        }
    }

    private fun pressControl(control: Int) {
        when (control) {
            JUMP -> { jumpBuffer = .13f; jumpHeld = true }
            ATTACK -> attackHeld = true
            DASH -> startDash()
            PAUSE -> if (!gameOver && !won) paused = !paused
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val sx = 960f / width
        val sy = 540f / height
        val index = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(index) * sx
                val y = event.getY(index) * sy
                if (gameOver || won) {
                    if (x in 340f..620f && y in 285f..375f) resetGame()
                    return true
                }
                if (paused) {
                    if (x in 340f..620f && y in 285f..375f) paused = false
                    return true
                }
                val id = event.getPointerId(index)
                val control = controlAt(x, y)
                if (control != 0) {
                    pointers.put(id, control)
                    pressControl(control)
                    refreshControls()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val id = event.getPointerId(i)
                    val x = event.getX(i) * sx
                    val y = event.getY(i) * sy
                    val old = pointers.get(id, 0)
                    val next = controlAt(x, y)
                    if (old != next) {
                        pointers.delete(id)
                        if (next != 0) {
                            pointers.put(id, next)
                            if (next == JUMP && old != JUMP) pressControl(JUMP)
                            if (next == ATTACK) pressControl(ATTACK)
                        }
                    }
                }
                refreshControls()
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val id = event.getPointerId(index)
                pointers.delete(id)
                refreshControls()
            }
        }
        return true
    }
}
