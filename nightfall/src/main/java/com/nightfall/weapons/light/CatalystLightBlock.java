package com.nightfall.weapons.light;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;

/** Legacy invisible lamp retained solely to migrate existing worlds.
 * Every state now emits zero light; scheduled ticks restore original air. */
public final class CatalystLightBlock extends Block {
    public static final BooleanProperty CAVE_AIR=BooleanProperty.create("cave_air");
    public static final IntegerProperty LEVEL=IntegerProperty.create("level",0,14);
    public CatalystLightBlock(){
        super(BlockBehaviour.Properties.of().noCollission().noOcclusion().replaceable().noLootTable()
            .strength(0f).lightLevel(s->0).pushReaction(PushReaction.DESTROY));
        registerDefaultState(stateDefinition.any().setValue(CAVE_AIR,false).setValue(LEVEL,14));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(CAVE_AIR,LEVEL);}
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return Shapes.empty();}
    @Override public boolean propagatesSkylightDown(BlockState s,BlockGetter l,BlockPos p){return true;}
    @Override public float getShadeBrightness(BlockState s,BlockGetter l,BlockPos p){return 1;}
    @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){
        super.onPlace(s,l,p,old,moving);
        if(l instanceof ServerLevel server)server.scheduleTick(p,this,20);
    }
    @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource r){
        restore(l,p);
    }
    static void restore(ServerLevel l,BlockPos p){
        if(!l.hasChunkAt(p))return;
        BlockState state=l.getBlockState(p);
        if(state.getBlock() instanceof CatalystLightBlock){
            l.setBlock(p,(state.getValue(CAVE_AIR)?Blocks.CAVE_AIR:Blocks.AIR).defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            l.getChunkSource().getLightEngine().checkBlock(p);
        }
    }
}
