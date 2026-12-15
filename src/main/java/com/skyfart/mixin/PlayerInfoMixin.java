package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.misc.StreamerSkins;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Streamer Mode: default skins for other players. */
@Mixin(PlayerInfo.class)
public abstract class PlayerInfoMixin {

    @ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
    private PlayerSkin skyfart$defaultSkin(PlayerSkin skin) {
        return StreamerSkins.of((PlayerInfo) (Object) this, skin);
    }
}
