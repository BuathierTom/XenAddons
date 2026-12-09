package xenus.xenaddons.render.nvg

import com.mojang.blaze3d.GpuFormat
import com.mojang.blaze3d.opengl.GlTexture
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.textures.FilterMode
import com.mojang.blaze3d.textures.GpuTexture
import com.mojang.blaze3d.textures.GpuTextureView
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.gui.render.GuiRenderer
import net.minecraft.client.gui.render.TextureSetup
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher
import net.minecraft.client.renderer.state.gui.BlitRenderState
import net.minecraft.client.renderer.state.gui.GuiRenderState
import org.lwjgl.opengl.GL33C
import java.nio.ByteBuffer
import kotlin.math.min

class XenNvgSpecialElementRenderer : PictureInPictureRenderer<XenNvgRenderState>() {
    private var texture: GpuTexture? = null
    private var textureView: GpuTextureView? = null
    private var textureFresh = false
    private var framebuffer = 0
    private var framebufferTexture = 0

    override fun getRenderStateClass(): Class<XenNvgRenderState> = XenNvgRenderState::class.java

    override fun prepare(
        state: XenNvgRenderState,
        guiRenderState: GuiRenderState,
        featureRenderDispatcher: FeatureRenderDispatcher,
        guiScale: Int
    ) {
        val pixelWidth = (state.x1() - state.x0()) * guiScale
        val pixelHeight = (state.y1() - state.y0()) * guiScale
        if (pixelWidth <= 0 || pixelHeight <= 0) return

        val view = prepareTexture(pixelWidth, pixelHeight)
        val rendered = if (XenNvgContext.isOffscreen()) {
            renderOffscreen(view, pixelWidth, pixelHeight, state)
        } else {
            renderDirect(view, pixelWidth, pixelHeight, state)
        }
        if (!rendered) return

        guiRenderState.addBlitToCurrentLayer(
            BlitRenderState(
                RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
                TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)),
                state.pose(),
                state.x0(),
                state.y0(),
                state.x1(),
                state.y1(),
                0f,
                1f,
                1f,
                0f,
                -1,
                state.scissorArea(),
                null
            )
        )
    }

    override fun renderToTexture(state: XenNvgRenderState, poseStack: PoseStack, submitNodeCollector: SubmitNodeCollector) {}

    private fun renderDirect(view: GpuTextureView, pixelWidth: Int, pixelHeight: Int, state: XenNvgRenderState): Boolean {
        val glTexture = view.texture() as? GlTexture ?: return false

        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(view.texture(), GuiRenderer.CLEAR_COLOR)
        XenNvgGlState.preserve {
            GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, framebufferFor(glTexture.glId()))
            GL33C.glViewport(0, 0, pixelWidth, pixelHeight)
            GL33C.glBindSampler(0, 0)
            XenNvgRenderer.beginFrame(pixelWidth.toFloat(), pixelHeight.toFloat())
            state.renderContent().run()
            XenNvgRenderer.endFrame()
        }
        return true
    }

    private fun renderOffscreen(view: GpuTextureView, pixelWidth: Int, pixelHeight: Int, state: XenNvgRenderState): Boolean {
        val rendered = XenNvgContext.renderOffscreen(
            pixelWidth,
            pixelHeight,
            textureFresh,
            {
                XenNvgRenderer.beginFrame(pixelWidth.toFloat(), pixelHeight.toFloat())
                state.renderContent().run()
                XenNvgRenderer.endFrame()
            }
        ) { pixels ->
            uploadPixels(view.texture(), pixels, pixelWidth, pixelHeight)
            textureFresh = false
        }
        return rendered && !textureFresh
    }

    private fun uploadPixels(destination: GpuTexture, pixels: ByteBuffer, width: Int, height: Int) {
        val encoder = RenderSystem.getDevice().createCommandEncoder()
        val rowBytes = width * 4
        val rowsPerChunk = (UPLOAD_CHUNK_BYTES / rowBytes).coerceIn(1, height)
        var y = 0
        while (y < height) {
            val rows = min(rowsPerChunk, height - y)
            encoder.writeToTexture(destination, pixels.slice(y * rowBytes, rows * rowBytes), 0, 0, 0, y, width, rows)
            y += rows
        }
    }

    override fun getTextureLabel(): String = "xenaddons_nvg"

    override fun close() {
        releaseTexture()
        if (framebuffer != 0) {
            GL33C.glDeleteFramebuffers(framebuffer)
            framebuffer = 0
            framebufferTexture = 0
        }
        super.close()
    }

    private fun prepareTexture(width: Int, height: Int): GpuTextureView {
        val current = texture
        val currentView = textureView
        if (current != null && currentView != null && current.getWidth(0) == width && current.getHeight(0) == height) {
            return currentView
        }

        releaseTexture()
        val device = RenderSystem.getDevice()
        val created = device.createTexture(
            "UI xenaddons_nvg texture",
            GpuTexture.USAGE_COPY_DST or GpuTexture.USAGE_TEXTURE_BINDING or GpuTexture.USAGE_RENDER_ATTACHMENT,
            GpuFormat.RGBA8_UNORM,
            width,
            height,
            1,
            1
        )
        val createdView = device.createTextureView(created)
        texture = created
        textureView = createdView
        textureFresh = true
        return createdView
    }

    private fun releaseTexture() {
        textureView?.close()
        textureView = null
        texture?.close()
        texture = null
    }

    private fun framebufferFor(textureId: Int): Int {
        if (framebuffer == 0) framebuffer = GL33C.glGenFramebuffers()
        if (framebufferTexture != textureId) {
            GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, framebuffer)
            GL33C.glFramebufferTexture2D(GL33C.GL_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_TEXTURE_2D, textureId, 0)
            framebufferTexture = textureId
        }
        return framebuffer
    }

    private companion object {
        const val UPLOAD_CHUNK_BYTES = 448 * 1024
    }
}
