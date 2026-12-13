package io.github.tbenassi.com.hotdeposit.client.gui;

import io.github.tbenassi.com.hotdeposit.client.Vec2i;
import io.github.tbenassi.com.hotdeposit.client.mixin.HandledScreenAccessor;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import java.util.Optional;
import java.util.function.Function;

@Environment(EnvType.CLIENT)
public class CustomCheckboxWidget extends AbstractWidget {
    private static final Identifier TEXTURE_CUSTOM = Identifier.fromNamespaceAndPath("hot-deposit", "textures/gui/checkbox_texture.png");
    private static final int TEXTURE_WIDTH = 64;
    private static final int TEXTURE_HEIGHT = 64;
    private static final int TEXT_COLOR = 0x636363;
    private final boolean showMessage;
    private final AbstractContainerScreen<?> parent;
    private final Optional<Function<HandledScreenAccessor, Vec2i>> posUpdater;
    private boolean checked;
    private final Callback callback;

    CustomCheckboxWidget(int x, int y, int width, int height,
                         Component message, boolean checked, Callback callback, Boolean showMessage, AbstractContainerScreen<?> parent,
                         Optional<Function<HandledScreenAccessor, Vec2i>> posUpdater
    ) {
        super(x, y, width, height, message);
        this.checked = checked;
        this.callback = callback;
        this.showMessage = showMessage;
        this.parent = parent;
        this.posUpdater = posUpdater;
        this.setTooltip(Tooltip.create(message));
        Screens.getWidgets(parent).add(this);
    }

    @Override
    public void onClick(MouseButtonEvent click, boolean doubled) {
        this.checked = !this.checked;
        this.callback.onValueChange(this, this.checked);
    }

    public boolean isChecked() {
        return this.checked;
    }

    private void setPos(Vec2i pos) {
        setX(pos.x());
        setY(pos.y());
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput builder) {
        builder.add(NarratedElementType.TITLE, this.createNarrationMessage());
        if (this.active) {
            if (this.isFocused()) {
                builder.add(NarratedElementType.USAGE, Component.translatable("narration.checkbox.usage.focused"));
            } else {
                builder.add(NarratedElementType.USAGE, Component.translatable("narration.checkbox.usage.hovered"));
            }
        }
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        posUpdater.ifPresent(updater -> setPos(updater.apply((HandledScreenAccessor) parent)));

        // Calculate the u/v coordinates based on the state
        float u = this.isHovered() ? 15.0F : 0.0F;
        float v = this.isChecked() ? 15.0F : 0.0F;

        graphics.blit(
                GuiPipeline.TEXTURED,
                TEXTURE_CUSTOM,
                getX(), getY(),
                u, v,
                this.width, this.height,
                TEXTURE_WIDTH, TEXTURE_HEIGHT);

        if (this.showMessage) {
            Font textRenderer = Minecraft.getInstance().font;
            int textX = getX() - 50;
            int textY = getY() + (this.height - 8) / 2;
            graphics.text(textRenderer, this.getMessage(), textX, textY, TEXT_COLOR, false);
        }
    }

    @Environment(value=EnvType.CLIENT)
    public interface Callback {
        CustomCheckboxWidget.Callback EMPTY = (checkbox, checked) -> {};

        void onValueChange(CustomCheckboxWidget var1, boolean var2);
    }

    public static CustomCheckboxWidget.Builder builder(AbstractContainerScreen<?> parent, Component text) {
        return new CustomCheckboxWidget.Builder(parent, text);
    }

    @Environment(value=EnvType.CLIENT)
    public static class Builder {
        private final Component message;
        private boolean showMessage = false;
        private int width = 15;
        private int height = 15;
        private int x = 0;
        private int y = 0;
        private CustomCheckboxWidget.Callback callback = CustomCheckboxWidget.Callback.EMPTY;
        private boolean checked = false;
        private final AbstractContainerScreen<?> parent;
        private Optional<Function<HandledScreenAccessor, Vec2i>> posUpdater = Optional.empty();

        Builder(AbstractContainerScreen<?> parent, Component message) {
            this.parent = parent;
            this.message = message;
            if (!this.message.getString().isEmpty())
                this.showMessage = true;
        }

        public Builder pos(int x, int y) {
            this.x = x;
            this.y = y;
            return this;
        }

        public Builder callback(CustomCheckboxWidget.Callback callback) {
            this.callback = callback;
            return this;
        }

        public Builder checked(boolean checked) {
            this.checked = checked;
            return this;
        }

        public Builder size(int width, int height) {
            this.width = width;
            this.height = height;
            return this;
        }

        public Builder posUpdater(Function<HandledScreenAccessor, Vec2i> posUpdater) {
            this.posUpdater = Optional.ofNullable(posUpdater);
            return this;
        }

        public void build() {
            CustomCheckboxWidget.Callback callback = this.callback != null ? this.callback : (checkbox, checked) -> {
                this.callback.onValueChange(checkbox, checked);
            };
            new CustomCheckboxWidget(this.x, this.y, this.width, this.height, this.message, this.checked, callback,
                    this.showMessage, this.parent, this.posUpdater);
        }
    }
}
