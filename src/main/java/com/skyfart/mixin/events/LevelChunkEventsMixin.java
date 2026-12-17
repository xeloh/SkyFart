package com.skyfart.mixin.events;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.skyfart.events.BlockUpdateEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(LevelChunk.class)
public abstract class LevelChunkEventsMixin {

    @Shadow @Final Level level;

    @WrapOperation(method = "setBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState skyfart$onBlockChange(LevelChunkSection section, int sectionX, int sectionY, int sectionZ, BlockState state, Operation<BlockState> original, @Local(argsOnly = true, name = "pos") BlockPos pos) {
        BlockState old = original.call(section, sectionX, sectionY, sectionZ, state);
        if (old != state && this.level.isClientSide()) new BlockUpdateEvent(pos, old, state).postAndCatch();
        return old;
    }
}
