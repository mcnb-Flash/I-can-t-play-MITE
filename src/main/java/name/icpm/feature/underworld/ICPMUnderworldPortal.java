package name.icpm.feature.underworld;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Random;

/**
 * 地下世界传送门方块（1.12.2 端，对应 R196 {@code BlockPortal} 的「主世界↔地下世界」路线）。
 *
 * <p>R196 1.6.4 行为要点（判决源 BlockPortal.tryToCreatePortal_ / onEntityCollidedWithBlock）：
 *  - 黑曜石框架（4×5、内部 2×3）+ 打火石点燃 → 生成传送门；
 *  - 实体触碰传送门 → 按所在维度决定目的地（主世界↔地下世界，坐标 ÷8/×8，类比地狱门缩放）；
 *  - 传送门不掉落、不可碰撞、半透明发光。
 *
 * <p>平台取舍（记录，非跳过）：R196 的传送门是「主世界/地下世界/地狱」三向共用的单一方块
 * （用 metadata 区分），且含符文门（runegate）体系。本 1.12.2 移植先落地最关键的
 * 「主世界↔地下世界」单向门，不动原版地狱门、不纠缠符文门——这些是后续 Phase 2b 的待办，
 * 在 MEMORY 中标注。坐标缩放沿用主树 ICPMPortalHandler 的 ÷8/×8 法则（与 MITE 替换地狱
 * 为地下世界的原值一致）。
 */
public final class ICPMUnderworldPortal extends Block {

    public static final ICPMUnderworldPortal INSTANCE = new ICPMUnderworldPortal();

    private static final AxisAlignedBB NULL_AABB_LOCAL = new AxisAlignedBB(0.0, 0.0, 0.0, 0.0, 0.0, 0.0);

    private ICPMUnderworldPortal() {
        super(Material.PORTAL);
        this.setHardness(-1.0F);
        this.setLightLevel(0.75F);
        this.setLightOpacity(0);
        this.setRegistryName("icpm", "underworld_portal");
        this.setTranslationKey("underworld_portal");
        this.setCreativeTab(ICPM.CREATIVE_TAB);
    }

    /** 订阅 RegistryEvent.Register&lt;Block&gt; 注册传送门方块。 */
    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().register(INSTANCE);
    }

    /** 订阅 RegistryEvent.Register&lt;Item&gt; 注册对应 ItemBlock。 */
    @SubscribeEvent
    public static void registerItemBlocks(RegistryEvent.Register<Item> event) {
        ItemBlock ib = new ItemBlock(INSTANCE);
        ib.setRegistryName(INSTANCE.getRegistryName());
        ib.setCreativeTab(ICPM.CREATIVE_TAB);
        event.getRegistry().register(ib);
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    @Override
    public BlockRenderLayer getRenderLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, net.minecraft.world.IBlockAccess worldIn, BlockPos pos) {
        return NULL_AABB_LOCAL;
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos,
                                      AxisAlignedBB entityBox, List<AxisAlignedBB> collidingBoxes,
                                      @Nullable Entity entityIn, boolean isActualState) {
        // 无碰撞框：传送门不阻挡移动
    }

    /**
     * 实体触碰传送门 → 触发传送（仅服务端、仅玩家、冷却期内忽略）。
     * 目的地由所在维度推断：地下世界(-2)→主世界(0)，否则→地下世界(-2)。
     */
    @Override
    public void onEntityCollision(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
        if (worldIn.isRemote) {
            return;
        }
        if (!(entityIn instanceof net.minecraft.entity.player.EntityPlayerMP)) {
            return;
        }
        ICPMUnderworldPortalHandler.tryTeleport((net.minecraft.entity.player.EntityPlayerMP) entityIn, pos);
    }

    @Override
    public int quantityDropped(Random random) {
        // 破坏不掉落（与原版地狱门一致）
        return 0;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return null;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, net.minecraft.entity.player.EntityPlayer player) {
        return false;
    }
}
