package khoa.tools.client.controls;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;

/** Duck interface implemented by the mixin on vanilla {@code KeyBindsList.KeyEntry}. */
public interface KeyEntryAccess {
	KeyMapping khoa$mapping();

	Button khoa$changeButton();

	Button khoa$resetButton();
}
