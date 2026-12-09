package xenus.xenaddons.render.nvg

import org.lwjgl.opengl.GL33C
import org.lwjgl.system.MemoryStack

class XenNvgGlState private constructor() {
    private val activeTexture = GL33C.glGetInteger(GL33C.GL_ACTIVE_TEXTURE)
    private val activeTextureBinding = GL33C.glGetInteger(GL33C.GL_TEXTURE_BINDING_2D)
    private val firstUnitTextureBinding = firstUnitInteger(GL33C.GL_TEXTURE_BINDING_2D)
    private val firstUnitSamplerBinding = firstUnitInteger(GL33C.GL_SAMPLER_BINDING)
    private val program = GL33C.glGetInteger(GL33C.GL_CURRENT_PROGRAM)
    private val vertexArray = GL33C.glGetInteger(GL33C.GL_VERTEX_ARRAY_BINDING)
    private val arrayBuffer = GL33C.glGetInteger(GL33C.GL_ARRAY_BUFFER_BINDING)
    private val uniformBuffer = GL33C.glGetInteger(GL33C.GL_UNIFORM_BUFFER_BINDING)
    private val firstUniformBlockBuffer = GL33C.glGetIntegeri(GL33C.GL_UNIFORM_BUFFER_BINDING, 0)
    private val firstUniformBlockStart = GL33C.glGetInteger64i(GL33C.GL_UNIFORM_BUFFER_START, 0)
    private val firstUniformBlockSize = GL33C.glGetInteger64i(GL33C.GL_UNIFORM_BUFFER_SIZE, 0)
    private val drawFramebuffer = GL33C.glGetInteger(GL33C.GL_DRAW_FRAMEBUFFER_BINDING)
    private val readFramebuffer = GL33C.glGetInteger(GL33C.GL_READ_FRAMEBUFFER_BINDING)
    private val viewport = IntArray(4).also { GL33C.glGetIntegerv(GL33C.GL_VIEWPORT, it) }
    private val unpackAlignment = GL33C.glGetInteger(GL33C.GL_UNPACK_ALIGNMENT)
    private val unpackRowLength = GL33C.glGetInteger(GL33C.GL_UNPACK_ROW_LENGTH)
    private val unpackSkipPixels = GL33C.glGetInteger(GL33C.GL_UNPACK_SKIP_PIXELS)
    private val unpackSkipRows = GL33C.glGetInteger(GL33C.GL_UNPACK_SKIP_ROWS)
    private val blend = GL33C.glIsEnabled(GL33C.GL_BLEND)
    private val blendSrcRgb = GL33C.glGetInteger(GL33C.GL_BLEND_SRC_RGB)
    private val blendDstRgb = GL33C.glGetInteger(GL33C.GL_BLEND_DST_RGB)
    private val blendSrcAlpha = GL33C.glGetInteger(GL33C.GL_BLEND_SRC_ALPHA)
    private val blendDstAlpha = GL33C.glGetInteger(GL33C.GL_BLEND_DST_ALPHA)
    private val depthTest = GL33C.glIsEnabled(GL33C.GL_DEPTH_TEST)
    private val cullFace = GL33C.glIsEnabled(GL33C.GL_CULL_FACE)
    private val cullFaceMode = GL33C.glGetInteger(GL33C.GL_CULL_FACE_MODE)
    private val frontFace = GL33C.glGetInteger(GL33C.GL_FRONT_FACE)
    private val scissorTest = GL33C.glIsEnabled(GL33C.GL_SCISSOR_TEST)
    private val stencilTest = GL33C.glIsEnabled(GL33C.GL_STENCIL_TEST)
    private val stencilWriteMask = GL33C.glGetInteger(GL33C.GL_STENCIL_WRITEMASK)
    private val stencilBackWriteMask = GL33C.glGetInteger(GL33C.GL_STENCIL_BACK_WRITEMASK)
    private val colorMask = MemoryStack.stackPush().use { stack ->
        val buffer = stack.malloc(4)
        GL33C.glGetBooleanv(GL33C.GL_COLOR_WRITEMASK, buffer)
        BooleanArray(4) { buffer.get(it).toInt() != 0 }
    }

    private fun firstUnitInteger(name: Int): Int {
        GL33C.glActiveTexture(GL33C.GL_TEXTURE0)
        val value = GL33C.glGetInteger(name)
        GL33C.glActiveTexture(activeTexture)
        return value
    }

    private fun restore() {
        GL33C.glBindFramebuffer(GL33C.GL_DRAW_FRAMEBUFFER, drawFramebuffer)
        GL33C.glBindFramebuffer(GL33C.GL_READ_FRAMEBUFFER, readFramebuffer)
        GL33C.glViewport(viewport[0], viewport[1], viewport[2], viewport[3])

        GL33C.glUseProgram(program)
        GL33C.glBindVertexArray(vertexArray)
        GL33C.glBindBuffer(GL33C.GL_ARRAY_BUFFER, arrayBuffer)
        if (firstUniformBlockBuffer != 0 && firstUniformBlockSize > 0L) {
            GL33C.glBindBufferRange(GL33C.GL_UNIFORM_BUFFER, 0, firstUniformBlockBuffer, firstUniformBlockStart, firstUniformBlockSize)
        } else {
            GL33C.glBindBufferBase(GL33C.GL_UNIFORM_BUFFER, 0, firstUniformBlockBuffer)
        }
        GL33C.glBindBuffer(GL33C.GL_UNIFORM_BUFFER, uniformBuffer)

        GL33C.glPixelStorei(GL33C.GL_UNPACK_ALIGNMENT, unpackAlignment)
        GL33C.glPixelStorei(GL33C.GL_UNPACK_ROW_LENGTH, unpackRowLength)
        GL33C.glPixelStorei(GL33C.GL_UNPACK_SKIP_PIXELS, unpackSkipPixels)
        GL33C.glPixelStorei(GL33C.GL_UNPACK_SKIP_ROWS, unpackSkipRows)

        GL33C.glActiveTexture(GL33C.GL_TEXTURE0)
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, firstUnitTextureBinding)
        GL33C.glBindSampler(0, firstUnitSamplerBinding)
        GL33C.glActiveTexture(activeTexture)
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, activeTextureBinding)

        setEnabled(GL33C.GL_BLEND, blend)
        GL33C.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha)
        setEnabled(GL33C.GL_DEPTH_TEST, depthTest)
        setEnabled(GL33C.GL_CULL_FACE, cullFace)
        GL33C.glCullFace(cullFaceMode)
        GL33C.glFrontFace(frontFace)
        setEnabled(GL33C.GL_SCISSOR_TEST, scissorTest)
        setEnabled(GL33C.GL_STENCIL_TEST, stencilTest)
        GL33C.glStencilMaskSeparate(GL33C.GL_FRONT, stencilWriteMask)
        GL33C.glStencilMaskSeparate(GL33C.GL_BACK, stencilBackWriteMask)
        GL33C.glColorMask(colorMask[0], colorMask[1], colorMask[2], colorMask[3])
    }

    private fun setEnabled(capability: Int, enabled: Boolean) {
        if (enabled) GL33C.glEnable(capability) else GL33C.glDisable(capability)
    }

    companion object {
        fun <T> preserve(block: () -> T): T {
            val state = XenNvgGlState()
            try {
                return block()
            } finally {
                state.restore()
            }
        }
    }
}
