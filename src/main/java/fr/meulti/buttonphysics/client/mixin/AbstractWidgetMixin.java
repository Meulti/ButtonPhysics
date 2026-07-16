package fr.meulti.buttonphysics.client.mixin;

import com.mojang.math.Axis;
import fr.meulti.buttonphysics.client.engine.PhysicsEngine;
import fr.meulti.buttonphysics.client.engine.PhysicsEngineHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractWidget.class)
public abstract class AbstractWidgetMixin {

    @Inject(method = "mouseClicked(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (PhysicsEngineHolder.getEngine().onMouseClick((AbstractWidget) (Object) this, mouseX, mouseY, button)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void onMouseReleased(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        PhysicsEngine.ReleaseResult result =
                PhysicsEngineHolder.getEngine().onMouseRelease((AbstractWidget) (Object) this, mouseX, mouseY, button);

        if (result == PhysicsEngine.ReleaseResult.WAS_DRAG) {
            cir.setReturnValue(true);
        } else if (result == PhysicsEngine.ReleaseResult.WAS_CLICK) {
            AbstractWidgetAccessor accessor = (AbstractWidgetAccessor) (Object) this;
            accessor.buttonphysics$invokePlayDownSound(Minecraft.getInstance().getSoundManager());
            accessor.buttonphysics$invokeOnClick(mouseX, mouseY);
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("HEAD"))
    private void buttonphysics$pushRotation(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        AbstractWidget self = (AbstractWidget) (Object) this;
        double angle = PhysicsEngineHolder.getEngine().getAngle(self);

        double centerX = self.getX() + self.getWidth() / 2.0;
        double centerY = self.getY() + self.getHeight() / 2.0;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(centerX, centerY, 0);
        guiGraphics.pose().mulPose(Axis.ZP.rotation((float) angle));
        guiGraphics.pose().translate(-centerX, -centerY, 0);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("TAIL"))
    private void buttonphysics$popRotation(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        guiGraphics.pose().popPose();
    }
}