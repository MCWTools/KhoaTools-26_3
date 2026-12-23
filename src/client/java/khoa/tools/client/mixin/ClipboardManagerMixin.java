package khoa.tools.client.mixin;

import java.nio.ByteBuffer;

import org.lwjgl.sdl.SDLClipboard;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.platform.ClipboardManager;

/**
 * 26.3 encodes clipboard text on the LWJGL stack (64 KiB), so a long copy (a large KhoaCopy, a big script) crashes the
 * game with "Out of stack space". Long text is encoded on the heap instead. 26.4 fixed this itself.
 */
@Mixin(ClipboardManager.class)
public class ClipboardManagerMixin {
	/** UTF-8 needs at most 3 bytes per char, so anything up to this length still fits on the stack. */
	private static final int KHOATOOLS$STACK_SAFE_CHARS = 8192;

	@Inject(method = "setClipboard", at = @At("HEAD"), cancellable = true)
	private void khoatools$setLongClipboard(String text, CallbackInfo ci) {
		if (text.length() <= KHOATOOLS$STACK_SAFE_CHARS) {
			return;
		}
		ByteBuffer buffer = MemoryUtil.memUTF8(text);
		try {
			if (!SDLClipboard.SDL_SetClipboardText(buffer)) {
				LoggerFactory.getLogger("khoatools").error("Failed to set clipboard: {}", SDLError.SDL_GetError());
			}
		} finally {
			MemoryUtil.memFree(buffer);
		}
		ci.cancel();
	}
}
