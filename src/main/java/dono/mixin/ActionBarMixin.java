package dono.mixin;

import dono.DonoMod;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sunucular odeme bildirimini action bar paketiyle de gonderebilir. */
@Mixin(ClientPacketListener.class)
public class ActionBarMixin {
    @Inject(method = "setActionBarText", at = @At("TAIL"))
    private void donutdono$actionBar(ClientboundSetActionBarTextPacket packet, CallbackInfo ci) {
        DonoMod.actionBar(packet.text().getString());
    }
}
