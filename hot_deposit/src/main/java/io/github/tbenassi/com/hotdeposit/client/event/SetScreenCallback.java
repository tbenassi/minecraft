package io.github.tbenassi.com.hotdeposit.client.event;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionResult;

@Environment(EnvType.CLIENT)
@FunctionalInterface
public interface SetScreenCallback {

    Event<SetScreenCallback> EVENT = EventFactory.createArrayBacked(SetScreenCallback.class,
            listeners -> screen -> {
                for (SetScreenCallback listener : listeners) {
                    InteractionResult result = listener.update(screen);
                    if (result != InteractionResult.PASS) {
                        return result;
                    }
                }
                return InteractionResult.PASS;
            });

    InteractionResult update(Screen screen);
}
