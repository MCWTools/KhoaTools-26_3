package khoa.tools.client.mixin;

import net.minecraft.client.CommandHistory;
import net.minecraft.client.gui.components.ChatComponent;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChatComponent.class)
public interface ChatComponentHistoryAccessor {
	@Accessor("commandHistory")
	CommandHistory khoatools$getCommandHistory();
}
