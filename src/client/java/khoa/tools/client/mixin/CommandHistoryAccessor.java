package khoa.tools.client.mixin;

import net.minecraft.client.CommandHistory;
import net.minecraft.util.ArrayListDeque;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CommandHistory.class)
public interface CommandHistoryAccessor {
	@Accessor("lastCommands")
	ArrayListDeque<String> khoatools$getLastCommands();
}
