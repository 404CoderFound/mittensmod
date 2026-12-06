package dev.mittens;

import com.mojang.serialization.MapCodec;
import dev.mittens.story.HorrorDirector;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class ChessTableBlock extends Block {
    private static final MapCodec<ChessTableBlock> CODEC = createCodec(ChessTableBlock::new);
    ChessTableBlock(Settings settings) {
        super(settings);
    }

    @Override
    public MapCodec<ChessTableBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (player instanceof ServerPlayerEntity serverPlayer) {
            HorrorDirector.openChess(serverPlayer, 1, true);
        }
        return ActionResult.success(world.isClient());
    }
}
