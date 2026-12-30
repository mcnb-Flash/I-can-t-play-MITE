package name.icpm.client.model;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * R196 {@code ModelInvisibleStalker}（1.12.2 移植）。
 *
 * <p>R196 三类亡灵（{@code EntityGhoul} / {@code EntityWight} / {@code EntityShadow}）
 * 的渲染器 {@code RenderGhoul/RenderWight/RenderShadow} 全部使用同一模型
 * （{@code new ModelInvisibleStalker()}，阴影半径 0.5）。</p>
 *
 * <p>模型本体就是 64×32 布局的 {@link ModelBiped}，只在姿势上把手改成前伸
 * （僵尸式 {@code rotateAngleX = -π/2}），并叠加挥臂摆动。1.12.2 的
 * {@code ModelBiped(0,0,64,32)} 与原版 1.6.4 的 UV 布局完全一致，
 * 因此 MITE 1.6.4 的 64×32 贴图可直接用，无需转换。</p>
 */
@SideOnly(Side.CLIENT)
public class ModelInvisibleStalker extends ModelBiped {

    public ModelInvisibleStalker() {
        super(0.0F, 0.0F, 64, 32);
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks,
                                  float netHeadYaw, float headPitch, float scaleFactor, Entity entityIn) {
        super.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scaleFactor, entityIn);
        // R196 用 ModelBiped.onGround（1.12.2 叫 swingProgress）驱动手臂摆动
        float swing = MathHelper.sin(this.swingProgress * (float) Math.PI);
        float swingInv = MathHelper.sin((1.0F - (1.0F - this.swingProgress) * (1.0F - this.swingProgress))
                * (float) Math.PI);

        this.bipedRightArm.rotateAngleZ = 0.0F;
        this.bipedLeftArm.rotateAngleZ = 0.0F;
        this.bipedRightArm.rotateAngleY = -(0.1F - swing * 0.6F);
        this.bipedLeftArm.rotateAngleY = 0.1F - swing * 0.6F;
        this.bipedRightArm.rotateAngleX = -1.5707964F;
        this.bipedLeftArm.rotateAngleX = -1.5707964F;
        this.bipedRightArm.rotateAngleX -= swing * 1.2F - swingInv * 0.4F;
        this.bipedLeftArm.rotateAngleX -= swing * 1.2F - swingInv * 0.4F;
        this.bipedRightArm.rotateAngleZ += MathHelper.cos(ageInTicks * 0.09F) * 0.05F + 0.05F;
        this.bipedLeftArm.rotateAngleZ -= MathHelper.cos(ageInTicks * 0.09F) * 0.05F + 0.05F;
        this.bipedRightArm.rotateAngleX += MathHelper.sin(ageInTicks * 0.067F) * 0.05F;
        this.bipedLeftArm.rotateAngleX -= MathHelper.sin(ageInTicks * 0.067F) * 0.05F;
    }
}
