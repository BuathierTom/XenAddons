package xenus.xenaddons.render.nvg

import com.mojang.blaze3d.systems.RenderSystem
import org.lwjgl.opengl.GL
import xenus.xenaddons.XenAddons
import java.nio.ByteBuffer

object XenNvgContext {
    private var resolved = false
    private var available = false
    private var offscreen: XenNvgOffscreenContext? = null

    fun backendName(): String =
        runCatching { RenderSystem.getDevice().deviceInfo.backendName() }.getOrDefault("Unknown")

    fun isAvailable(): Boolean {
        resolve()
        return available
    }

    fun isOffscreen(): Boolean {
        resolve()
        return offscreen != null
    }

    @JvmStatic
    fun ownsWindow(windowId: Int): Boolean = XenNvgOffscreenContext.ownsWindow(windowId)

    fun <T> use(block: () -> T): T {
        resolve()
        offscreen?.let { return it.use(block) }
        check(available) { "No OpenGL context is available for NanoVG" }
        return XenNvgGlState.preserve(block)
    }

    fun renderOffscreen(width: Int, height: Int, content: () -> Unit): ByteBuffer? =
        offscreen?.render(width, height, content)

    private fun resolve() {
        if (resolved) return
        resolved = true
        if (usesMinecraftContext()) {
            available = true
            return
        }
        offscreen = runCatching { XenNvgOffscreenContext.create() }
            .onFailure { XenAddons.LOGGER.warn("Failed to create the NanoVG OpenGL context for the {} backend", backendName(), it) }
            .getOrNull()
        available = offscreen != null
    }

    private fun usesMinecraftContext(): Boolean = runCatching {
        backendName() == "OpenGL" && GL.getCapabilities().OpenGL33
    }.getOrDefault(false)
}
