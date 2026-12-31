package dev.orbitwright.block;

import com.mojang.serialization.MapCodec;
import dev.orbitwright.registry.ModBlockEntities;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.util.List;

/** Keeps the air around itself fit to breathe, see {@link dev.orbitwright.space.LifeSupport}. */
public class LifeSupportBlock extends BlockWithEntity {
	/** Only tells the world that it is there; it has nothing to do and never ticks. */
	public static final class Unit extends BlockEntity {
		public Unit(BlockPos pos, BlockState state) {
			super(ModBlockEntities.LIFE_SUPPORT, pos, state);
		}
	}

	public LifeSupportBlock(Settings settings) {
		super(settings);
	}

	@Override
	protected MapCodec<? extends BlockWithEntity> getCodec() {
		return createCodec(LifeSupportBlock::new);
	}

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return new Unit(pos, state);
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.MODEL;
	}

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		if (random.nextInt(3) == 0) world.addParticle(ParticleTypes.CLOUD, pos.getX() + .5 + random.nextGaussian() * .15, pos.getY() + 1.05, pos.getZ() + .5 + random.nextGaussian() * .15, 0, .03, 0);
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.orbitwright.life_support").formatted(Formatting.GRAY));
	}
}
