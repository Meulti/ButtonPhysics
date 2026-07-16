package fr.meulti.buttonphysics.client.mixin;

import fr.meulti.buttonphysics.client.engine.PhysicsEngineHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(Screen.class)
public class ScreenMixin {

    @Shadow public int width;
    @Shadow public int height;
    @Shadow private final List<Renderable> renderables = new ArrayList<>();

    @Inject(method = "init(Lnet/minecraft/client/Minecraft;II)V", at = @At("TAIL"))
    private void onInit(CallbackInfo ci) {
        PhysicsEngineHolder.getEngine().reset();

        for (Renderable renderable : this.renderables) {
            if (renderable instanceof AbstractWidget widget) {
                PhysicsEngineHolder.getEngine().registerWidget(widget);
            }
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void onRender(CallbackInfo ci) {
        double mouseX = Minecraft.getInstance().mouseHandler.xpos() * (double)this.width / (double)Minecraft.getInstance().getWindow().getScreenWidth();
        double mouseY = Minecraft.getInstance().mouseHandler.ypos() * (double)this.height / (double)Minecraft.getInstance().getWindow().getScreenHeight();

        PhysicsEngineHolder.getEngine().update(this.width, this.height, mouseX, mouseY);
    }
}