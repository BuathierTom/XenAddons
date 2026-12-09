package xenus.xenaddons.render.nvg

import org.lwjgl.opengl.GL
import org.lwjgl.opengl.GL33C
import org.lwjgl.opengl.GLCapabilities
import java.nio.ByteBuffer
//? if <26.3 {
import org.lwjgl.glfw.GLFW
//?} else {
/*import org.lwjgl.sdl.SDLError
import org.lwjgl.sdl.SDLVideo
import org.lwjgl.system.SharedLibrary
*///?}

class XenNvgOffscreenContext private constructor(
    private val window: Long,
    private val context: Long,
    private val capabilities: GLCapabilities
) {
    private var depth = 0
    private var previousWindow = 0L
    private var previousContext = 0L
    private var previousCapabilities: GLCapabilities? = null
    private var framebuffer = 0
    private var colorTexture = 0
    private var framebufferWidth = 0
    private var framebufferHeight = 0
    private val packBuffers = IntArray(PACK_BUFFER_COUNT)
    private val packFences = LongArray(PACK_BUFFER_COUNT)
    private val packFrames = LongArray(PACK_BUFFER_COUNT)
    private var packBufferSize = 0L
    private var nextPackBuffer = 0
    private var frameCounter = 0L
    private var lastRenderTime = 0L

    fun <T> use(block: () -> T): T {
        if (depth == 0) makeCurrent()
        depth++
        try {
            return block()
        } finally {
            depth--
            if (depth == 0) release()
        }
    }

    fun render(width: Int, height: Int, waitForFrame: Boolean, content: () -> Unit, upload: (ByteBuffer) -> Unit) = use {
        val now = System.nanoTime()
        val restart = waitForFrame || now - lastRenderTime > RESTART_DELAY_NANOS
        lastRenderTime = now

        GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, framebufferFor(width, height))
        GL33C.glViewport(0, 0, width, height)
        GL33C.glClearColor(0f, 0f, 0f, 0f)
        GL33C.glClear(GL33C.GL_COLOR_BUFFER_BIT)
        content()

        val size = width.toLong() * height * 4
        if (size != packBufferSize) allocatePackBuffers(size)
        if (restart) deletePackFences()

        val index = nextPackBuffer
        nextPackBuffer = (index + 1) % PACK_BUFFER_COUNT
        deletePackFence(index)
        GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, framebuffer)
        GL33C.glBindBuffer(GL33C.GL_PIXEL_PACK_BUFFER, packBuffers[index])
        GL33C.glPixelStorei(GL33C.GL_PACK_ALIGNMENT, 4)
        GL33C.glReadPixels(0, 0, width, height, GL33C.GL_RGBA, GL33C.GL_UNSIGNED_BYTE, 0L)
        packFences[index] = GL33C.glFenceSync(GL33C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
        packFrames[index] = ++frameCounter
        GL33C.glFlush()

        val ready = if (restart) index else newestReadyPackBuffer()
        if (ready >= 0) uploadPackBuffer(ready, size, upload)
        GL33C.glBindBuffer(GL33C.GL_PIXEL_PACK_BUFFER, 0)
    }

    private fun allocatePackBuffers(size: Long) {
        deletePackFences()
        for (i in packBuffers.indices) {
            if (packBuffers[i] == 0) packBuffers[i] = GL33C.glGenBuffers()
            GL33C.glBindBuffer(GL33C.GL_PIXEL_PACK_BUFFER, packBuffers[i])
            GL33C.glBufferData(GL33C.GL_PIXEL_PACK_BUFFER, size, GL33C.GL_STREAM_READ)
        }
        packBufferSize = size
        nextPackBuffer = 0
    }

    private fun newestReadyPackBuffer(): Int {
        var newest = -1
        for (i in packFences.indices) {
            val fence = packFences[i]
            if (fence == 0L || (newest >= 0 && packFrames[i] <= packFrames[newest])) continue
            val status = GL33C.glClientWaitSync(fence, 0, 0L)
            if (status == GL33C.GL_ALREADY_SIGNALED || status == GL33C.GL_CONDITION_SATISFIED) newest = i
        }
        return newest
    }

    private fun uploadPackBuffer(index: Int, size: Long, upload: (ByteBuffer) -> Unit) {
        GL33C.glBindBuffer(GL33C.GL_PIXEL_PACK_BUFFER, packBuffers[index])
        val pixels = GL33C.glMapBufferRange(GL33C.GL_PIXEL_PACK_BUFFER, 0L, size, GL33C.GL_MAP_READ_BIT)
        if (pixels != null) {
            try {
                upload(pixels)
            } finally {
                GL33C.glUnmapBuffer(GL33C.GL_PIXEL_PACK_BUFFER)
            }
        }
        val frame = packFrames[index]
        for (i in packFences.indices) {
            if (packFrames[i] <= frame) deletePackFence(i)
        }
    }

    private fun deletePackFences() {
        for (i in packFences.indices) deletePackFence(i)
    }

    private fun deletePackFence(index: Int) {
        val fence = packFences[index]
        if (fence == 0L) return
        GL33C.glDeleteSync(fence)
        packFences[index] = 0L
    }

    private fun makeCurrent() {
        val currentCapabilities = runCatching { GL.getCapabilities() }.getOrNull()
        //? if <26.3 {
        val currentWindow = GLFW.glfwGetCurrentContext()
        val currentContext = currentWindow
        GLFW.glfwMakeContextCurrent(window)
        //?} else {
        /*val currentWindow = SDLVideo.SDL_GL_GetCurrentWindow()
        val currentContext = SDLVideo.SDL_GL_GetCurrentContext()
        check(SDLVideo.SDL_GL_MakeCurrent(window, context)) {
            "Failed to make the NanoVG OpenGL context current: ${SDLError.SDL_GetError()}"
        }
        *///?}
        previousWindow = currentWindow
        previousContext = currentContext
        previousCapabilities = currentCapabilities
        GL.setCapabilities(capabilities)
    }

    private fun release() {
        restoreContext(previousWindow, previousContext)
        GL.setCapabilities(previousCapabilities)
        previousCapabilities = null
    }

    private fun framebufferFor(width: Int, height: Int): Int {
        if (framebuffer == 0) {
            framebuffer = GL33C.glGenFramebuffers()
            colorTexture = GL33C.glGenTextures()
        }
        if (width != framebufferWidth || height != framebufferHeight) {
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, colorTexture)
            GL33C.glTexImage2D(
                GL33C.GL_TEXTURE_2D,
                0,
                GL33C.GL_RGBA8,
                width,
                height,
                0,
                GL33C.GL_RGBA,
                GL33C.GL_UNSIGNED_BYTE,
                null as ByteBuffer?
            )
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, 0)
            GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, framebuffer)
            GL33C.glFramebufferTexture2D(GL33C.GL_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_TEXTURE_2D, colorTexture, 0)
            framebufferWidth = width
            framebufferHeight = height
        }
        return framebuffer
    }

    companion object {
        private const val PACK_BUFFER_COUNT = 3
        private const val RESTART_DELAY_NANOS = 250_000_000L
        private var windowId = 0

        fun ownsWindow(id: Int): Boolean = windowId != 0 && id == windowId

        fun create(): XenNvgOffscreenContext {
            val previousCapabilities = runCatching { GL.getCapabilities() }.getOrNull()
            //? if <26.3 {
            val previousWindow = GLFW.glfwGetCurrentContext()
            val previousContext = previousWindow
            GLFW.glfwDefaultWindowHints()
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE)
            GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE)
            GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_OPENGL_API)
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_CREATION_API, GLFW.GLFW_NATIVE_CONTEXT_API)
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3)
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3)
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE)
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE)
            val window = GLFW.glfwCreateWindow(16, 16, "XenAddons NanoVG", 0L, 0L)
            GLFW.glfwDefaultWindowHints()
            check(window != 0L) { "Failed to create the hidden OpenGL window" }
            val context = window
            GLFW.glfwMakeContextCurrent(window)
            //?} else {
            /*if (GL.getFunctionProvider() == null) GL.create()
            val provider = checkNotNull(GL.getFunctionProvider()) { "Failed to load the OpenGL library" }
            check(SDLVideo.SDL_GL_LoadLibrary((provider as? SharedLibrary)?.path)) {
                "Failed to load the OpenGL library: ${SDLError.SDL_GetError()}"
            }
            if (provider.getFunctionAddress("glGetError") != SDLVideo.SDL_GL_GetProcAddress("glGetError")) {
                SDLVideo.SDL_GL_UnloadLibrary()
                error("SDL and LWJGL resolved different OpenGL libraries")
            }
            val previousWindow = SDLVideo.SDL_GL_GetCurrentWindow()
            val previousContext = SDLVideo.SDL_GL_GetCurrentContext()
            SDLVideo.SDL_GL_ResetAttributes()
            SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_CONTEXT_MAJOR_VERSION, 3)
            SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_CONTEXT_MINOR_VERSION, 3)
            SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_CONTEXT_PROFILE_MASK, SDLVideo.SDL_GL_CONTEXT_PROFILE_CORE)
            SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_CONTEXT_FLAGS, SDLVideo.SDL_GL_CONTEXT_FORWARD_COMPATIBLE_FLAG)
            val window = SDLVideo.SDL_CreateWindow("XenAddons NanoVG", 16, 16, SDLVideo.SDL_WINDOW_OPENGL or SDLVideo.SDL_WINDOW_HIDDEN)
            if (window == 0L) {
                SDLVideo.SDL_GL_ResetAttributes()
                error("Failed to create the hidden OpenGL window: ${SDLError.SDL_GetError()}")
            }
            windowId = SDLVideo.SDL_GetWindowID(window)
            val context = SDLVideo.SDL_GL_CreateContext(window)
            SDLVideo.SDL_GL_ResetAttributes()
            if (context == 0L) {
                val reason = SDLError.SDL_GetError()
                SDLVideo.SDL_DestroyWindow(window)
                restoreContext(previousWindow, previousContext)
                error("Failed to create the hidden OpenGL context: $reason")
            }
            *///?}
            try {
                val capabilities = GL.createCapabilities()
                check(capabilities.OpenGL33) { "The hidden OpenGL context does not support OpenGL 3.3" }
                return XenNvgOffscreenContext(window, context, capabilities)
            } catch (t: Throwable) {
                destroy(window, context)
                throw t
            } finally {
                restoreContext(previousWindow, previousContext)
                GL.setCapabilities(previousCapabilities)
            }
        }

        private fun restoreContext(window: Long, context: Long) {
            //? if <26.3 {
            GLFW.glfwMakeContextCurrent(context)
            //?} else {
            /*SDLVideo.SDL_GL_MakeCurrent(window, context)
            *///?}
        }

        private fun destroy(window: Long, context: Long) {
            //? if <26.3 {
            GLFW.glfwDestroyWindow(window)
            //?} else {
            /*SDLVideo.SDL_GL_DestroyContext(context)
            SDLVideo.SDL_DestroyWindow(window)
            *///?}
        }
    }
}
