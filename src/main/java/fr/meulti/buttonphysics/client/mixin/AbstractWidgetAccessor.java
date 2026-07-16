package fr.meulti.buttonphysics.client.mixin;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractWidget.class)
public interface AbstractWidgetAccessor {

    @Invoker("onClick")
    void buttonphysics$invokeOnClick(double mouseX, double mouseY);

    @Invoker("playDownSound")
    void buttonphysics$invokePlayDownSound(SoundManager soundManager);
}