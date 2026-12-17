package com.skyfart.dev;

import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.NonNull;

/** A chest screen of {@link MockMenus}: the normal one, except that it is filled here and closes without telling a server. */
public class MockScreen extends ContainerScreen {

    public final MockMenus.@NonNull Mock mock;
    public final long openedAt = System.currentTimeMillis();
    private boolean filled;

    public MockScreen(ChestMenu menu, Inventory inventory, Component title, MockMenus.Mock mock) {
        super(menu, inventory, title);
        this.mock = mock;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.filled) {
            MockMenus.tick(this);
            return;
        }
        this.filled = true;
        MockMenus.fill(this);
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int buttonNum, ContainerInput containerInput) {
        int before = MockMenus.clickCount();
        super.slotClicked(slot, slotId, buttonNum, containerInput);
        if (MockMenus.clickCount() == before && slot != null && slot.hasItem()) MockMenus.onBlocked(slot);
    }

    @Override
    public void removed() {
        super.removed();
        MockMenus.closed(this.mock);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(null);
    }
}
