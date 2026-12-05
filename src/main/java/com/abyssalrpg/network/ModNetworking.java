package com.abyssalrpg.network;

import com.abyssalrpg.combat.BlueRoseCombatHandler;
import com.abyssalrpg.combat.CerberusArmorHandler;
import com.abyssalrpg.combat.CrimsonPolearmCombatHandler;
import com.abyssalrpg.combat.DualBladeCombatHandler;
import com.abyssalrpg.combat.ExcaliburCombatHandler;
import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.combat.MuramasaCombatHandler;
import com.abyssalrpg.combat.NightSkyCombatHandler;
import com.abyssalrpg.combat.SeaWeaponsCombatHandler;
import com.abyssalrpg.combat.TogetsuCombatHandler;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ModNetworking {
    private ModNetworking() {
    }

    public static void registerPayloads() {
        PayloadTypeRegistry.playS2C().register(ScreenShakePayload.TYPE, ScreenShakePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(JormungandrPathSyncPayload.TYPE, JormungandrPathSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(JormungandrVfxPayload.TYPE, JormungandrVfxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(NightmareVfxPayload.TYPE, NightmareVfxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HydraVfxPayload.TYPE, HydraVfxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(LeviathanVfxPayload.TYPE, LeviathanVfxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CerberusVfxPayload.TYPE, CerberusVfxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CinderDragonVfxPayload.TYPE, CinderDragonVfxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FenrirVfxPayload.TYPE, FenrirVfxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CyclopsVfxPayload.TYPE, CyclopsVfxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(DualBladeVfxPayload.TYPE, DualBladeVfxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(DualBladeComboPayload.TYPE, DualBladeComboPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(TogetsuSyncPayload.TYPE, TogetsuSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ExcaliburSyncPayload.TYPE, ExcaliburSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ExcaliburPassiveSyncPayload.TYPE, ExcaliburPassiveSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(KatanaSyncPayload.TYPE, KatanaSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SeaWeaponsSyncPayload.TYPE, SeaWeaponsSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MuramasaSyncPayload.TYPE, MuramasaSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CrimsonPolearmSyncPayload.TYPE, CrimsonPolearmSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CerberusArmorSyncPayload.TYPE, CerberusArmorSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(NightSkySyncPayload.TYPE, NightSkySyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BlueRoseSyncPayload.TYPE, BlueRoseSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(KiritoSkillVfxPayload.TYPE, KiritoSkillVfxPayload.CODEC);

        PayloadTypeRegistry.playC2S().register(DualBladeSlashC2SPayload.TYPE, DualBladeSlashC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DualBladeSlashC2SPayload.TYPE, (payload, context) -> context
                .server().execute(() -> DualBladeCombatHandler.handleSlashPacket(context.player(), payload)));

        PayloadTypeRegistry.playC2S().register(TogetsuActionC2SPayload.TYPE, TogetsuActionC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TogetsuActionC2SPayload.TYPE, (payload, context) -> context.server()
                .execute(() -> TogetsuCombatHandler.handleActionPacket(context.player(), payload)));

        PayloadTypeRegistry.playC2S().register(TogetsuColorC2SPayload.TYPE, TogetsuColorC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TogetsuColorC2SPayload.TYPE, (payload, context) -> context.server()
                .execute(() -> TogetsuCombatHandler.handleColorPacket(context.player(), payload)));

        PayloadTypeRegistry.playC2S().register(ExcaliburActionC2SPayload.TYPE, ExcaliburActionC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ExcaliburActionC2SPayload.TYPE, (payload, context) -> context
                .server().execute(() -> ExcaliburCombatHandler.handleActionPacket(context.player(), payload)));

        PayloadTypeRegistry.playC2S().register(KatanaActionC2SPayload.TYPE, KatanaActionC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(KatanaActionC2SPayload.TYPE, (payload, context) -> context.server()
                .execute(() -> KatanaCombatHandler.handleActionPacket(context.player(), payload)));

        PayloadTypeRegistry.playC2S().register(SeaWeaponsActionC2SPayload.TYPE, SeaWeaponsActionC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SeaWeaponsActionC2SPayload.TYPE, (payload, context) -> context
                .server().execute(() -> SeaWeaponsCombatHandler.handleActionPacket(context.player(), payload)));

        PayloadTypeRegistry.playC2S().register(MuramasaActionC2SPayload.TYPE, MuramasaActionC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MuramasaActionC2SPayload.TYPE, (payload, context) -> context
                .server().execute(() -> MuramasaCombatHandler.handleActionPacket(context.player(), payload)));

        PayloadTypeRegistry.playC2S().register(CrimsonPolearmActionC2SPayload.TYPE,
                CrimsonPolearmActionC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CrimsonPolearmActionC2SPayload.TYPE, (payload, context) -> context
                .server().execute(() -> CrimsonPolearmCombatHandler.handleActionPacket(context.player(), payload)));

        PayloadTypeRegistry.playC2S().register(CerberusArmorActionC2SPayload.TYPE, CerberusArmorActionC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CerberusArmorActionC2SPayload.TYPE, (payload, context) -> context
                .server().execute(() -> CerberusArmorHandler.handleActionPacket(context.player(), payload)));

        PayloadTypeRegistry.playC2S().register(NightSkyActionC2SPayload.TYPE, NightSkyActionC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(NightSkyActionC2SPayload.TYPE, (payload, context) -> context
                .server().execute(() -> NightSkyCombatHandler.handleActionPacket(context.player(), payload)));

        PayloadTypeRegistry.playC2S().register(BlueRoseActionC2SPayload.TYPE, BlueRoseActionC2SPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BlueRoseActionC2SPayload.TYPE, (payload, context) -> context
                .server().execute(() -> BlueRoseCombatHandler.handleActionPacket(context.player(), payload)));
    }

    public static void sendShakeNearby(ServerLevel level, Vec3 center, double radius, float intensity, int ticks) {
        AABB box = new AABB(center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            double dist = p.position().distanceTo(center);
            if (dist <= radius) {
                float scaled = (float) (intensity * (1.0 - (dist / radius) * 0.65));
                ServerPlayNetworking.send(p, new ScreenShakePayload(scaled, ticks));
            }
        }
    }

    /** Gửi 1 gói tin VFX Additive sắc nét cho Boss Nightmare Knight v4 (vòng phép Fairy Tail, vệt kiếm đỏ đen, 0 khói mù). */
    public static void sendNightmareVfxNearby(ServerLevel level, byte kind, Vec3 pos, Vec3 dir,
                                              float radius, int aux) {
        double syncDist = 112.0;
        AABB box = new AABB(pos.x - syncDist, pos.y - 56.0, pos.z - syncDist,
                pos.x + syncDist, pos.y + 72.0, pos.z + syncDist);
        NightmareVfxPayload payload = new NightmareVfxPayload(
                kind, pos.x, pos.y, pos.z,
                (float) dir.x, (float) dir.y, (float) dir.z, radius, aux);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(pos) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** Overload tương thích ngược cho NightmareBoneSpikeEntity cũ. */
    public static void sendNightmareVfxNearby(ServerLevel level, byte kind, Vec3 pos, Vec3 dir,
                                              float radius, boolean enraged) {
        sendNightmareVfxNearby(level, kind, pos, dir, radius, enraged ? 1 : 0);
    }

    /** Gửi 1 gói tin VFX gọn nhẹ của Spirit Hydra 4 Đầu sang Client (vòng phép Fairy Tail, vệt xanh linh hồn, 0 khói bụi). */
    public static void sendHydraVfxNearby(ServerLevel level, byte kind, Vec3 pos, Vec3 dir,
                                          float radius, int aux) {
        double syncDist = 88.0;
        AABB box = new AABB(pos.x - syncDist, pos.y - 44.0, pos.z - syncDist,
                pos.x + syncDist, pos.y + 52.0, pos.z + syncDist);
        HydraVfxPayload payload = new HydraVfxPayload(
                kind, pos.x, pos.y, pos.z,
                (float) dir.x, (float) dir.y, (float) dir.z, radius, aux);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(pos) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** Gửi 1 gói tin VFX siêu gọn của Leviathan v3 sang Client (vòng phép Fairy Tail 2D xanh biển - cam vàng, 0 khói mù). */
    public static void sendLeviathanVfxNearby(ServerLevel level, byte kind, Vec3 pos, Vec3 dir,
                                              float radius, int aux) {
        double syncDist = 96.0;
        AABB box = new AABB(pos.x - syncDist, pos.y - 48.0, pos.z - syncDist,
                pos.x + syncDist, pos.y + 60.0, pos.z + syncDist);
        LeviathanVfxPayload payload = new LeviathanVfxPayload(
                kind, pos.x, pos.y, pos.z,
                (float) dir.x, (float) dir.y, (float) dir.z, radius, aux);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(pos) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** Gửi 1 gói tin VFX Additive cam đỏ dung nham siêu gọn của Cerberus v5 sang Client (0 khói mù). */
    public static void sendCerberusVfxNearby(ServerLevel level, byte kind, Vec3 pos, Vec3 dir,
                                             float radius, int aux) {
        double syncDist = 92.0;
        AABB box = new AABB(pos.x - syncDist, pos.y - 44.0, pos.z - syncDist,
                pos.x + syncDist, pos.y + 56.0, pos.z + syncDist);
        CerberusVfxPayload payload = new CerberusVfxPayload(
                kind, pos.x, pos.y, pos.z,
                (float) dir.x, (float) dir.y, (float) dir.z, radius, aux);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(pos) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /**
     * Gửi 1 gói tin VFX siêu gọn của Cinder Dragon sang Client (0 vòng lặp
     * sendParticles trên server).
     */
    public static void sendCinderDragonVfxNearby(ServerLevel level, byte kind, Vec3 pos, Vec3 dir,
            float radius, boolean enraged) {
        double syncDist = 88.0;
        AABB box = new AABB(pos.x - syncDist, pos.y - 44.0, pos.z - syncDist,
                pos.x + syncDist, pos.y + 54.0, pos.z + syncDist);
        CinderDragonVfxPayload payload = new CinderDragonVfxPayload(
                kind, pos.x, pos.y, pos.z,
                (float) dir.x, (float) dir.y, (float) dir.z, radius, enraged);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(pos) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** Gửi 1 gói tin VFX Additive cam đỏ sắc nét của Mini-Boss Cyclops Warden sang Client (0 khói mù). */
    public static void sendCyclopsVfxNearby(ServerLevel level, byte kind, Vec3 pos, Vec3 dir,
                                            float radius, int aux) {
        double syncDist = 76.0;
        AABB box = new AABB(pos.x - syncDist, pos.y - 32.0, pos.z - syncDist,
                pos.x + syncDist, pos.y + 42.0, pos.z + syncDist);
        CyclopsVfxPayload payload = new CyclopsVfxPayload(
                kind, pos.x, pos.y, pos.z,
                (float) dir.x, (float) dir.y, (float) dir.z, radius, aux);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(pos) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** Gửi 1 gói tin VFX siêu gọn của Boss Fel (Fenrir) sang Client (vòng phép Fairy Tail, vệt chém, kết giới). */
    public static void sendFenrirVfxNearby(ServerLevel level, byte kind, Vec3 pos, Vec3 dir,
                                           float radius, int aux) {
        double syncDist = 80.0;
        AABB box = new AABB(pos.x - syncDist, pos.y - 40.0, pos.z - syncDist,
                pos.x + syncDist, pos.y + 48.0, pos.z + syncDist);
        FenrirVfxPayload payload = new FenrirVfxPayload(
                kind, pos.x, pos.y, pos.z,
                (float) dir.x, (float) dir.y, (float) dir.z, radius, aux);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(pos) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** Gửi 1 gói tin VFX Anime sắc nét của Boss Rắn Jörmungandr v4 sang Client (vòng phép 2D Fairy Tail, vệt độc, 0 khói mù). */
    public static void sendJormungandrVfxNearby(ServerLevel level, byte kind, Vec3 pos, Vec3 dir,
                                                float radius, int aux) {
        double syncDist = 92.0;
        AABB box = new AABB(pos.x - syncDist, pos.y - 44.0, pos.z - syncDist,
                pos.x + syncDist, pos.y + 56.0, pos.z + syncDist);
        JormungandrVfxPayload payload = new JormungandrVfxPayload(
                kind, pos.x, pos.y, pos.z,
                (float) dir.x, (float) dir.y, (float) dir.z, radius, aux);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(pos) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** Gửi 1 gói tin VFX & đồng bộ nhịp Dual Blade siêu gọn tới người chơi trong bán kính 48 block. */
    public static void sendDualBladeVfxNearby(ServerLevel level, DualBladeVfxPayload payload) {
        double syncDist = 48.0;
        Vec3 pos = new Vec3(payload.x(), payload.y(), payload.z());
        AABB box = new AABB(pos.x - syncDist, pos.y - 24.0, pos.z - syncDist,
                pos.x + syncDist, pos.y + 24.0, pos.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(pos) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /**
     * Gửi gói tin đồng bộ animation toàn thân (`DualBladeComboPayload`) tới player
     * & mọi người chơi xung quanh (56 block).
     */
    public static void sendDualBladeComboNearby(ServerLevel level, Vec3 center, DualBladeComboPayload payload) {
        double syncDist = 56.0;
        AABB box = new AABB(center.x - syncDist, center.y - 28.0, center.z - syncDist,
                center.x + syncDist, center.y + 28.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** Gửi gói tin đồng bộ animation & VFX Togetsu / Song Nguyệt / Crescent Vorpal tới mọi người chơi trong bán kính 64 block. */
    public static void sendTogetsuSyncNearby(ServerLevel level, Vec3 center, TogetsuSyncPayload payload) {
        double syncDist = 64.0;
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /**
     * Gửi gói tin đồng bộ animation, slash & luồng ánh sáng EXCALIBUR! trong bán
     * kính 68 block.
     */
    public static void sendExcaliburSyncNearby(ServerLevel level, Vec3 center, ExcaliburSyncPayload payload) {
        double syncDist = 68.0;
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /**
     * Gửi gói tin đồng bộ animation, Sóng Triều (Đèn Lồng) & Xoáy Nước (Đinh Ba)
     * trong bán kính 72 block.
     */
    public static void sendSeaWeaponsSyncNearby(ServerLevel level, Vec3 center, SeaWeaponsSyncPayload payload) {
        double syncDist = 72.0;
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /**
     * Gửi gói tin đồng bộ animation, vệt chém vàng-đỏ, sóng Iaijutsu & Huyết Thệ
     * Muramasa trong bán kính 64 block.
     */
    public static void sendMuramasaSyncNearby(ServerLevel level, Vec3 center, MuramasaSyncPayload payload) {
        double syncDist = 64.0;
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /**
     * Gửi gói tin đồng bộ biến hình & combo 2 dạng của Crimson Moon's Semblance
     * trong bán kính 64 block.
     */
    public static void sendCrimsonPolearmSyncNearby(ServerLevel level, Vec3 center, CrimsonPolearmSyncPayload payload) {
        double syncDist = 64.0;
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /**
     * Gửi trạng thái co/bung 2 thanh đao cánh tay Giáp Cerberus tới chủ nhân &
     * người chơi xung quanh (72 block).
     */
    public static void sendCerberusArmorSyncNearby(ServerLevel level, ServerPlayer owner,
            CerberusArmorSyncPayload payload) {
        double syncDist = 72.0;
        Vec3 center = owner.position();
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        boolean sentToOwner = false;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
                if (p == owner) {
                    sentToOwner = true;
                }
            }
        }
        if (!sentToOwner) {
            ServerPlayNetworking.send(owner, payload);
        }
    }
    /** Gửi gói đồng bộ nội tại Excalibur (Ma lực, 13 Phong Ấn, Invisible Air, Hành Tinh, Avalon) tới người chơi xung quanh. */
    public static void sendExcaliburPassiveNearby(ServerLevel level, Vec3 center, ExcaliburPassiveSyncPayload payload) {
        double syncDist = 64.0;
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /**
     * Gửi gói đồng bộ HUD ma lực / đếm ngược Excalibur trực tiếp cho riêng người
     * cầm kiếm (giảm băng thông mạng).
     */
    public static void sendExcaliburPassiveToPlayer(ServerPlayer player, ExcaliburPassiveSyncPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    /** Gửi 1 gói đồng bộ nhẹ trực tiếp cho chính người chơi (ví dụ đồng bộ gauge Togetsu khi giảm không sửa ItemStack). */
    public static void sendTogetsuSyncToPlayer(ServerPlayer player, TogetsuSyncPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    /** Gửi gói tin đồng bộ rút/tra kiếm, chém & gạt đòn phản công Katana trong bán kính 64 block. */
    public static void sendKatanaSyncNearby(ServerLevel level, Vec3 center, KatanaSyncPayload payload) {
        double syncDist = 64.0;
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /**
     * Gửi gói tin đồng bộ kiếm kỹ & hiệu ứng tinh tú của Night-Sky Blade trong bán
     * kính 64 block.
     */
    public static void sendNightSkySyncNearby(ServerLevel level, Vec3 center, NightSkySyncPayload payload) {
        double syncDist = 64.0;
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /**
     * Gửi gói tin đồng bộ kiếm kỹ & hiệu ứng băng giá của Blue Rose Sword trong bán
     * kính 64 block.
     */
    public static void sendBlueRoseSyncNearby(ServerLevel level, Vec3 center, BlueRoseSyncPayload payload) {
        double syncDist = 64.0;
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** Gửi gói tin VFX 3D từng nhát chém Song Kiếm Kirito (`Starburst Stream`, `Double Circular`, `Sonic Leap`). */
    public static void sendKiritoSkillVfxNearby(ServerLevel level, Vec3 center, KiritoSkillVfxPayload payload) {
        double syncDist = 72.0;
        AABB box = new AABB(center.x - syncDist, center.y - 32.0, center.z - syncDist,
                center.x + syncDist, center.y + 32.0, center.z + syncDist);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (p.position().distanceToSqr(center) <= syncDist * syncDist) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }
}
