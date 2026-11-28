package com.abyssalrpg.network;

import com.abyssalrpg.AbyssalRpgMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Gói tin S2C siêu gọn đồng bộ toàn bộ VFX đặc biệt cho Song Đao Sung Jin-Woo.
 */
public record DualBladeVfxPayload(
        byte kind,
        int attackerId,
        byte comboStep,
        byte powerTier,
        double x,
        double y,
        double z,
        float dirX,
        float dirY,
        float dirZ
) implements CustomPacketPayload {
    public static final byte KIND_SLASH = 0;
    /** Tia sáng Chí Mạng sắc gọn khi kích hoạt Enchant Critical Strike hoặc 100% Backstab Crit. */
    public static final byte KIND_CRIT_STRIKE = 1;
    /** Bộc phát khói bóng tối tím đen (#4B0082/#8A2BE2) khi biến mất ở GĐ 1 Mutilation. */
    public static final byte KIND_MUTILATION_VANISH = 2;
    /** Spawn 1 Shadow Afterimage Clone vung dao tại (x,y,z) kèm vệt chém tím neon & tia sét #9400D3 (dirX=yaw, dirY=targetX, dirZ=targetZ). */
    public static final byte KIND_MUTILATION_AFTERIMAGE = 3;
    /** Cú bổ sấm sét Execution Drop (GĐ 3 Mutilation): nổ sóng xung kích tím đen + sét dọc tại (x,y,z), dirX=radius. */
    public static final byte KIND_MUTILATION_EXECUTION = 4;
    /** Hit 5 Ruler's Authority Slam: bùng nổ ma lực chữ X tím sáng rực tại (x,y,z). */
    public static final byte KIND_HIT5_RULER_SLAM = 5;
    /** Vital Strike Rush: 6–8 vòng sóng xuyên phá nhỏ màu tím neon tại đầu mũi dao (dirX=yawDeg, dirY=pitchDeg). */
    public static final byte KIND_VITAL_PIERCE_RINGS = 6;
    /** Shadow Step Backstab: bung khói đen tím tại vị trí cũ (x,y,z) + cắt cổ chữ X tím rực sau lưng mục tiêu (dirX/Y/Z = hitPos). */
    public static final byte KIND_BACKSTAB_SMOKE_X = 7;
    /** Ruler's Authority Dagger Toss: phóng 2 đoản đao xoay máy cưa bọc aura tím bay 6 blocks rồi hút về tay (dirX=yawDeg, dirY=pitchDeg, dirZ=dist). */
    public static final byte KIND_DAGGER_TOSS_FLIGHT = 8;
    /** Aerial Shadow Reaper Hit 3 (Thiên Thạch Đen): vụ nổ sóng xung kích bóng tối hất văng quái khi tiếp đất (dirX=radius). */
    public static final byte KIND_AIR_METEOR_IMPACT = 9;
    /** Dagger Deflect Parry: tóe tia lửa tím gạt văng vũ khí địch & mở khóa Phản Công Đoạt Mệnh (dirX=yawDeg). */
    public static final byte KIND_PARRY_DEFLECT_SPARK = 10;
    /** Shadow Mirage Dodge: để lại Tàn Ảnh Bóng Tối (Shadow Decoy) bị chém vỡ tan biến tại chỗ cũ (dirX=oldYawDeg, dirY=dashTargetX, dirZ=dashTargetZ). */
    public static final byte KIND_MIRAGE_DECOY_SHATTER = 11;
    /** Shadow Cross Block / Low Reverse Sweep Guard: tia lửa tím & rung nhẹ khi chặn đòn thành công. */
    public static final byte KIND_GUARD_BLOCK_SPARK = 12;

    public static final CustomPacketPayload.Type<DualBladeVfxPayload> TYPE =
            new CustomPacketPayload.Type<>(AbyssalRpgMod.id("dual_knife_vfx_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DualBladeVfxPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public DualBladeVfxPayload decode(RegistryFriendlyByteBuf buf) {
                    byte kind = buf.readByte();
                    int attackerId = ByteBufCodecs.VAR_INT.decode(buf);
                    byte comboStep = buf.readByte();
                    byte powerTier = buf.readByte();
                    double x = buf.readDouble();
                    double y = buf.readDouble();
                    double z = buf.readDouble();
                    float dirX = buf.readFloat();
                    float dirY = buf.readFloat();
                    float dirZ = buf.readFloat();
                    return new DualBladeVfxPayload(kind, attackerId, comboStep, powerTier, x, y, z, dirX, dirY, dirZ);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, DualBladeVfxPayload p) {
                    buf.writeByte(p.kind);
                    ByteBufCodecs.VAR_INT.encode(buf, p.attackerId);
                    buf.writeByte(p.comboStep);
                    buf.writeByte(p.powerTier);
                    buf.writeDouble(p.x);
                    buf.writeDouble(p.y);
                    buf.writeDouble(p.z);
                    buf.writeFloat(p.dirX);
                    buf.writeFloat(p.dirY);
                    buf.writeFloat(p.dirZ);
                }
            };

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
