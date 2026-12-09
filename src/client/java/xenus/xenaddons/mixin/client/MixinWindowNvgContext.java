package xenus.xenaddons.mixin.client;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
//? if >=26.3 {
/*import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDL_Event;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xenus.xenaddons.render.nvg.XenNvgContext;
*///?}

@Mixin(Window.class)
public abstract class MixinWindowNvgContext {
    //? if >=26.3 {
    /*@Inject(method = "handleEvent", at = @At("HEAD"), cancellable = true)
    private void xenaddons$ignoreNvgWindowEvents(SDL_Event event, CallbackInfo ci) {
        int type = event.type();
        if (type >= SDLEvents.SDL_EVENT_WINDOW_FIRST
            && type <= SDLEvents.SDL_EVENT_WINDOW_LAST
            && XenNvgContext.ownsWindow(event.window().windowID())) {
            ci.cancel();
        }
    }
    *///?}
}
