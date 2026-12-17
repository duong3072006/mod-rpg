package com.abyssalrpg.client;

import com.abyssalrpg.client.hud.BossBarHudRenderer;
import com.abyssalrpg.client.hud.CrimsonPolearmHudRenderer;
import com.abyssalrpg.client.hud.DualBladeHudRenderer;
import com.abyssalrpg.client.hud.ExcaliburHudRenderer;
import com.abyssalrpg.client.hud.KatanaHudRenderer;
import com.abyssalrpg.client.hud.MuramasaFlashHudRenderer;
import com.abyssalrpg.client.hud.MuramasaHudRenderer;
import com.abyssalrpg.client.hud.SeaWeaponsHudRenderer;
import com.abyssalrpg.client.hud.TogetsuHudRenderer;
import com.abyssalrpg.client.hud.TombguardOathHudRenderer;
import com.abyssalrpg.client.renderer.AltarEyeRenderer;
import com.abyssalrpg.client.renderer.AncientGemBowGeoRenderer;
import com.abyssalrpg.client.renderer.BlueRoseScabbardFeatureRenderer;
import com.abyssalrpg.client.renderer.BlueRoseSwordGeoRenderer;
import com.abyssalrpg.client.renderer.CerberusArmorRenderer;
import com.abyssalrpg.client.renderer.CerberusGeoRenderer;
import com.abyssalrpg.client.renderer.CinderDragonArmorRenderer;
import com.abyssalrpg.client.renderer.CinderDragonGeoRenderer;
import com.abyssalrpg.client.renderer.CinderDragonHitboxPartRenderer;
import com.abyssalrpg.client.renderer.CrimsonPolearmGeoRenderer;
import com.abyssalrpg.client.renderer.CryptSkeletonSoldierRenderer;
import com.abyssalrpg.client.renderer.CyclopsWardenGeoRenderer;
import com.abyssalrpg.client.renderer.DualBladeGeoRenderer;
import com.abyssalrpg.client.renderer.ExcaliburGeoRenderer;
import com.abyssalrpg.client.renderer.FenrirGeoRenderer;
import com.abyssalrpg.client.renderer.HydraHitboxPartRenderer;
import com.abyssalrpg.client.renderer.JormungandrGeoRenderer;
import com.abyssalrpg.client.renderer.JormungandrHitboxPartRenderer;
import com.abyssalrpg.client.renderer.KatanaItemRenderer;
import com.abyssalrpg.client.renderer.KirinGolemGeoRenderer;
import com.abyssalrpg.client.renderer.LeviathanGeoRenderer;
import com.abyssalrpg.client.renderer.MumeiGeoRenderer;
import com.abyssalrpg.client.renderer.MuramasaGeoRenderer;
import com.abyssalrpg.client.renderer.NightSkyBladeGeoRenderer;
import com.abyssalrpg.client.renderer.NightmareArmorRenderer;
import com.abyssalrpg.client.renderer.NightmareHitboxPartRenderer;
import com.abyssalrpg.client.renderer.NightmareKnightGeoRenderer;
import com.abyssalrpg.client.renderer.SeaTridentGeoRenderer;
import com.abyssalrpg.client.renderer.SoulfireArrowRenderer;
import com.abyssalrpg.client.renderer.SoulfireSkeletonArcherRenderer;
import com.abyssalrpg.client.renderer.SpiritHydraArmorRenderer;
import com.abyssalrpg.client.renderer.SpiritHydraGeoRenderer;
import com.abyssalrpg.client.renderer.TogetsuGeoRenderer;
import com.abyssalrpg.client.renderer.WezaemonGeoRenderer;
import com.abyssalrpg.client.anim.CrimsonPolearmAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimManager;
import com.abyssalrpg.client.anim.ExcaliburAnimManager;
import com.abyssalrpg.client.anim.KatanaAnimManager;
import com.abyssalrpg.client.anim.MuramasaAnimManager;
import com.abyssalrpg.client.anim.SeaWeaponsAnimManager;
import com.abyssalrpg.client.anim.TogetsuAnimManager;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.client.renderer.vfx.AbyssalOrbRenderer;
import com.abyssalrpg.client.renderer.vfx.CerberusVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.CinderDragonVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.CrimsonPolearmVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.CyclopsVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.DualBladeTrailRenderer;
import com.abyssalrpg.client.renderer.vfx.EnergySlashRenderer;
import com.abyssalrpg.client.renderer.vfx.EternalFlareStreakRenderer;
import com.abyssalrpg.client.renderer.vfx.ExcaliburVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.FenrirVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.JormungandrVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.KatanaVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.KiritoVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.KirinMissileRenderer;
import com.abyssalrpg.client.renderer.vfx.LaserBeamRenderer;
import com.abyssalrpg.client.renderer.vfx.LeviathanVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.MagicCircleRenderer;
import com.abyssalrpg.client.renderer.vfx.MuramasaVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.NightmareBoneSpikeRenderer;
import com.abyssalrpg.client.renderer.vfx.NightmareVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.PhantomTridentRenderer;
import com.abyssalrpg.client.renderer.vfx.PhoenixFlameRenderer;
import com.abyssalrpg.client.renderer.vfx.SeaWeaponsVfxRenderer;
import com.abyssalrpg.entity.vfx.PhantomTridentEntity;
import com.abyssalrpg.client.renderer.vfx.SeveredHydraHeadRenderer;
import com.abyssalrpg.client.renderer.vfx.ShockwaveRingRenderer;
import com.abyssalrpg.client.renderer.vfx.SpiritHydraVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.TogetsuVfxRenderer;
import com.abyssalrpg.client.renderer.vfx.VenomProjectileRenderer;
import com.abyssalrpg.client.renderer.vfx.WezaemonArenaBarrierRenderer;
import com.abyssalrpg.config.CinderDragonConfig;
import com.abyssalrpg.config.LeviathanConfig;
import com.abyssalrpg.config.NightmareKnightConfig;
import com.abyssalrpg.config.SpiritHydraConfig;
import com.abyssalrpg.entity.mythic.JormungandrBossEntity;
import com.abyssalrpg.item.BlueRoseSwordItem;
import com.abyssalrpg.item.CerberusArmorItem;
import com.abyssalrpg.item.CinderDragonArmorItem;
import com.abyssalrpg.item.CrimsonPolearmItem;
import com.abyssalrpg.item.DualBladeItem;
import com.abyssalrpg.item.ExcaliburItem;
import com.abyssalrpg.item.KatanaItem;
import com.abyssalrpg.item.MuramasaItem;
import com.abyssalrpg.item.NightSkyBladeItem;
import com.abyssalrpg.item.NightmareArmorItem;
import com.abyssalrpg.item.SeaTridentItem;
import com.abyssalrpg.item.SpiritHydraArmorItem;
import com.abyssalrpg.item.TogetsuItem;
import com.abyssalrpg.network.BlueRoseSyncPayload;
import com.abyssalrpg.network.CerberusArmorSyncPayload;
import com.abyssalrpg.network.CerberusVfxPayload;
import com.abyssalrpg.network.CinderDragonVfxPayload;
import com.abyssalrpg.network.CrimsonPolearmSyncPayload;
import com.abyssalrpg.network.CyclopsVfxPayload;
import com.abyssalrpg.network.DualBladeComboPayload;
import com.abyssalrpg.network.DualBladeVfxPayload;
import com.abyssalrpg.network.ExcaliburPassiveSyncPayload;
import com.abyssalrpg.network.ExcaliburSyncPayload;
import com.abyssalrpg.network.FenrirVfxPayload;
import com.abyssalrpg.network.HydraVfxPayload;
import com.abyssalrpg.network.JormungandrPathSyncPayload;
import com.abyssalrpg.network.JormungandrVfxPayload;
import com.abyssalrpg.network.KatanaSyncPayload;
import com.abyssalrpg.network.KiritoSkillVfxPayload;
import com.abyssalrpg.network.LeviathanVfxPayload;
import com.abyssalrpg.network.MuramasaSyncPayload;
import com.abyssalrpg.network.NightSkySyncPayload;
import com.abyssalrpg.network.NightmareVfxPayload;
import com.abyssalrpg.network.ScreenShakePayload;
import com.abyssalrpg.network.SeaWeaponsSyncPayload;
import com.abyssalrpg.network.TogetsuSyncPayload;
import com.abyssalrpg.network.WezaemonArenaSyncPayload;
import com.abyssalrpg.registry.ModBlockEntities;
import com.abyssalrpg.registry.ModBlocks;
import com.abyssalrpg.registry.ModEntities;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordClientInit;
import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordClientState;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;

public class AbyssalRpgClient implements ClientModInitializer {
    @Nullable
    private static ClientLevel lastClientLevel;

    private static void clearAllClientVfx() {
        DualBladeTrailRenderer.clear();
        TogetsuVfxRenderer.clear();
        ExcaliburVfxRenderer.clear();
        KatanaVfxRenderer.clearAll();
        CinderDragonVfxRenderer.clear();
        FenrirVfxRenderer.clear();
        SpiritHydraVfxRenderer.clear();
        JormungandrVfxRenderer.clearAll();
        LeviathanVfxRenderer.clearAll();
        CerberusVfxRenderer.clear();
        NightmareVfxRenderer.clearAll();
        CyclopsVfxRenderer.clear();
        SeaWeaponsVfxRenderer.clear();
        MuramasaVfxRenderer.clear();
        CrimsonPolearmVfxRenderer.clear();
        KiritoVfxRenderer.clearAll();
        WezaemonArenaClientState.clear();
        FrostSwordClientState.clearAll();
    }

    @Override
    public void onInitializeClient() {
        // Register Core & Mythological Boss Renderers (100% GeckoLib 4.8.3)
        EntityRendererRegistry.register(ModEntities.CINDER_DRAGON, CinderDragonGeoRenderer::new);
        EntityRendererRegistry.register(ModEntities.CINDER_DRAGON_HITBOX_PART, CinderDragonHitboxPartRenderer::new);

        EntityRendererRegistry.register(ModEntities.FENRIR_BOSS, FenrirGeoRenderer::new);
        // Spirit Hydra & Leviathan use dedicated GeckoLib 4.8.3 GeoEntityRenderer +
        // AutoGlowingGeoLayer!
        EntityRendererRegistry.register(ModEntities.HYDRA_BOSS, SpiritHydraGeoRenderer::new);
        EntityRendererRegistry.register(ModEntities.HYDRA_HITBOX_PART, HydraHitboxPartRenderer::new);
        EntityRendererRegistry.register(ModEntities.JORMUNGANDR_BOSS, JormungandrGeoRenderer::new);
        EntityRendererRegistry.register(ModEntities.JORMUNGANDR_HITBOX_PART, JormungandrHitboxPartRenderer::new);
        EntityRendererRegistry.register(ModEntities.VENOM_PROJECTILE, VenomProjectileRenderer::new);
        EntityRendererRegistry.register(ModEntities.LEVIATHAN_BOSS, LeviathanGeoRenderer::new);
        EntityRendererRegistry.register(ModEntities.CERBERUS, CerberusGeoRenderer::new);
        EntityRendererRegistry.register(ModEntities.NIGHTMARE_KNIGHT, NightmareKnightGeoRenderer::new);
        EntityRendererRegistry.register(ModEntities.NIGHTMARE_HITBOX_PART, NightmareHitboxPartRenderer::new);
        EntityRendererRegistry.register(ModEntities.CYCLOPS_WARDEN, CyclopsWardenGeoRenderer::new);
        EntityRendererRegistry.register(ModEntities.WEZAEMON_BOSS, WezaemonGeoRenderer::new);
        EntityRendererRegistry.register(ModEntities.KIRIN_GOLEM, KirinGolemGeoRenderer::new);
        EntityRendererRegistry.register(ModEntities.KIRIN_MISSILE, KirinMissileRenderer::new);
        EntityRendererRegistry.register(ModEntities.CRYPT_SKELETON_SOLDIER, CryptSkeletonSoldierRenderer::new);
        EntityRendererRegistry.register(ModEntities.SOULFIRE_SKELETON_ARCHER, SoulfireSkeletonArcherRenderer::new);
        EntityRendererRegistry.register(ModEntities.SOULFIRE_ARROW, SoulfireArrowRenderer::new);

        // Register all Custom 3D Rendered Boss Spell & VFX Entities!
        EntityRendererRegistry.register(ModEntities.MAGIC_CIRCLE, MagicCircleRenderer::new);
        EntityRendererRegistry.register(ModEntities.ENERGY_SLASH, EnergySlashRenderer::new);
        EntityRendererRegistry.register(ModEntities.ABYSSAL_ORB, AbyssalOrbRenderer::new);
        EntityRendererRegistry.register(ModEntities.LASER_BEAM, LaserBeamRenderer::new);
        EntityRendererRegistry.register(ModEntities.SHOCKWAVE_RING, ShockwaveRingRenderer::new);
        EntityRendererRegistry.register(ModEntities.SEVERED_HYDRA_HEAD, SeveredHydraHeadRenderer::new);
        EntityRendererRegistry.register(ModEntities.NIGHTMARE_BONE_SPIKE, NightmareBoneSpikeRenderer::new);
        EntityRendererRegistry.register(ModEntities.ETERNAL_FLARE_STREAK, EternalFlareStreakRenderer::new);
        EntityRendererRegistry.register(ModEntities.PHANTOM_TRIDENT, PhantomTridentRenderer::new);
        EntityRendererRegistry.register(ModEntities.PHOENIX_FLAME, PhoenixFlameRenderer::new);
        PhantomTridentEntity.clientTrailHook = SeaWeaponsVfxRenderer::recordPhantomTrailPoint;

        BlockEntityRenderers.register(ModBlockEntities.ALTAR_EYE, AltarEyeRenderer::new);
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.MYTHIC_SUMMON_ALTAR, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WEZAEMON_ALTAR, RenderType.cutout());
        HudRenderCallback.EVENT.register(BossBarHudRenderer::render);
        HudRenderCallback.EVENT.register(TogetsuHudRenderer::render);
        HudRenderCallback.EVENT.register(ExcaliburHudRenderer::render);
        HudRenderCallback.EVENT.register(SeaWeaponsHudRenderer::render);
        HudRenderCallback.EVENT.register(DualBladeHudRenderer::render);
        HudRenderCallback.EVENT.register(KatanaHudRenderer::render);
        HudRenderCallback.EVENT.register(MuramasaHudRenderer::render);
        HudRenderCallback.EVENT.register(CrimsonPolearmHudRenderer::render);
        HudRenderCallback.EVENT.register(MuramasaFlashHudRenderer::render);
        HudRenderCallback.EVENT.register(TombguardOathHudRenderer::render);
        TogetsuClientState.initKeybinds();
        KatanaClientState.initKeybinds();
        NightSkyClientState.initKeybinds();
        FrostSwordClientInit.initClient();

        // Đăng ký GeoItemRenderer 3D fullbright qua Fabric BuiltinItemRendererRegistry
        // (thuần client, 0 leak sang main)
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.DUAL_KNIFE,
                (stack, mode, matrices, vertexConsumers, light, overlay) ->
                        DualBladeGeoRenderer.getOrCreateInstance().renderByItem(
                                stack, mode, matrices, vertexConsumers, light, overlay));
        // Tắt hoán đổi đột ngột sang model X-Cross đối xứng của `dual_knife_blocking.json`;
        // First-Person Deflect Stance được nội suy mượt qua `guardProgress` trong `ItemInHandRendererMixin`.
        ItemProperties.register(ModItems.DUAL_KNIFE, ResourceLocation.withDefaultNamespace("blocking"),
                (stack, level, entity, seed) -> 0.0F);

        final TogetsuGeoRenderer[] togetsuRendererHolder = new TogetsuGeoRenderer[1];
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.TOGETSU,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> {
                    if (togetsuRendererHolder[0] == null) {
                        togetsuRendererHolder[0] = new TogetsuGeoRenderer();
                    }
                    togetsuRendererHolder[0].renderByItem(stack, mode, matrices, vertexConsumers, light, overlay);
                });

        final ExcaliburGeoRenderer[] excaliburRendererHolder = new ExcaliburGeoRenderer[1];
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.EXCALIBUR,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> {
                    if (excaliburRendererHolder[0] == null) {
                        excaliburRendererHolder[0] = new ExcaliburGeoRenderer();
                    }
                    excaliburRendererHolder[0].renderByItem(stack, mode, matrices, vertexConsumers, light, overlay);
                });

        final SeaTridentGeoRenderer[] seaTridentRendererHolder = new SeaTridentGeoRenderer[1];
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.SEA_TRIDENT,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> {
                    if (seaTridentRendererHolder[0] == null) {
                        seaTridentRendererHolder[0] = new SeaTridentGeoRenderer();
                    }
                    seaTridentRendererHolder[0].renderByItem(stack, mode, matrices, vertexConsumers, light, overlay);
                });

        final MuramasaGeoRenderer[] muramasaRendererHolder = new MuramasaGeoRenderer[1];
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.MURAMASA,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> {
                    if (muramasaRendererHolder[0] == null) {
                        muramasaRendererHolder[0] = new MuramasaGeoRenderer();
                    }
                    muramasaRendererHolder[0].renderByItem(stack, mode, matrices, vertexConsumers, light, overlay);
                });

        final CrimsonPolearmGeoRenderer[] crimsonPolearmRendererHolder = new CrimsonPolearmGeoRenderer[1];
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.CRIMSON_POLEARM,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> {
                    if (crimsonPolearmRendererHolder[0] == null) {
                        crimsonPolearmRendererHolder[0] = new CrimsonPolearmGeoRenderer();
                    }
                    crimsonPolearmRendererHolder[0].renderByItem(stack, mode, matrices, vertexConsumers, light,
                            overlay);
                });
        CrimsonPolearmItem.clientTransformKeyName = TogetsuClientState::getFuseKeyDisplayName;
        CrimsonPolearmItem.clientSkillKeyName = KatanaClientState::getSheathKeyDisplayName;

        final NightSkyBladeGeoRenderer[] nightSkyRendererHolder = new NightSkyBladeGeoRenderer[1];
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.NIGHT_SKY_BLADE,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> {
                    if (nightSkyRendererHolder[0] == null) {
                        nightSkyRendererHolder[0] = new NightSkyBladeGeoRenderer();
                    }
                    nightSkyRendererHolder[0].renderByItem(stack, mode, matrices, vertexConsumers, light, overlay);
                });
        NightSkyBladeItem.clientArt2KeyName = TogetsuClientState::getFuseKeyDisplayName;
        NightSkyBladeItem.clientSheathKeyName = KatanaClientState::getSheathKeyDisplayName;
        NightSkyBladeItem.clientClipResolver = stack -> NightSkyMixinBridge.resolveGeckoClipName(stack,
                NightSkyBladeGeoRenderer.getCurrentRenderEntityId());
        NightSkyBladeItem.clientCastLockCheck = NightSkyClientState::isLocalCastLocked;

        final BlueRoseSwordGeoRenderer[] blueRoseRendererHolder = new BlueRoseSwordGeoRenderer[1];
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.BLUE_ROSE_SWORD,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> {
                    if (blueRoseRendererHolder[0] == null) {
                        blueRoseRendererHolder[0] = new BlueRoseSwordGeoRenderer();
                    }
                    blueRoseRendererHolder[0].renderByItem(stack, mode, matrices, vertexConsumers, light, overlay);
                });
        final MumeiGeoRenderer[] mumeiRendererHolder = new MumeiGeoRenderer[1];
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.MUMEI,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> {
                    if (mumeiRendererHolder[0] == null) {
                        mumeiRendererHolder[0] = new MumeiGeoRenderer();
                    }
                    mumeiRendererHolder[0].renderByItem(stack, mode, matrices, vertexConsumers, light, overlay);
                });
        final AncientGemBowGeoRenderer[] ancientBowRendererHolder = new AncientGemBowGeoRenderer[1];
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.ANCIENT_GEM_BOW,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> {
                    if (ancientBowRendererHolder[0] == null) {
                        ancientBowRendererHolder[0] = new AncientGemBowGeoRenderer();
                    }
                    ancientBowRendererHolder[0].renderByItem(stack, mode, matrices, vertexConsumers, light, overlay);
                });
        BlueRoseSwordItem.clientArtKeyName = TogetsuClientState::getFuseKeyDisplayName;
        BlueRoseSwordItem.clientSheathKeyName = KatanaClientState::getSheathKeyDisplayName;
        BlueRoseSwordItem.clientClipResolver = stack -> BlueRoseMixinBridge.resolveGeckoClipName(stack,
                BlueRoseSwordGeoRenderer.getCurrentRenderEntityId());
        BlueRoseSwordItem.clientCastLockCheck = NightSkyClientState::isLocalCastLocked;

        // Đăng ký RenderLayer Vỏ Kiếm Hoa Hồng Xanh (`BlueRoseScabbardFeatureRenderer`) lên PlayerRenderer (Classic & Slim)!
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
            if (entityRenderer instanceof PlayerRenderer playerRenderer) {
                registrationHelper.register(new BlueRoseScabbardFeatureRenderer(playerRenderer));
            }
        });

        final KatanaItemRenderer katanaRenderer = new KatanaItemRenderer();
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.KATANA,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> katanaRenderer.renderByItem(stack, mode,
                        matrices, vertexConsumers, light, overlay));
        KatanaItem.clientSheathKeyName = KatanaClientState::getSheathKeyDisplayName;
        KatanaItem.clientIaidoKeyName = TogetsuClientState::getFuseKeyDisplayName;
        KatanaItem.clientIaidoOnCooldown = KatanaClientState::isIaidoOnCooldown;
        ExcaliburItem.clientUltKeyName = TogetsuClientState::getFuseKeyDisplayName;
        DualBladeItem.clientIsOffhandOccupied = () -> {
            LocalPlayer p = Minecraft.getInstance().player;
            return p != null && !p.getOffhandItem().isEmpty();
        };
        DualBladeItem.clientSkillKeyName = TogetsuClientState::getFuseKeyDisplayName;
        SeaTridentItem.clientIsOffhandOccupied = DualBladeItem.clientIsOffhandOccupied;
        SeaTridentItem.clientSkillKeyName = TogetsuClientState::getFuseKeyDisplayName;
        SeaTridentItem.clientWhirlpoolKeyName = TogetsuClientState::getFuseKeyDisplayName;
        MuramasaItem.clientIsOffhandOccupied = DualBladeItem.clientIsOffhandOccupied;
        MuramasaItem.clientAwakenKeyName = TogetsuClientState::getFuseKeyDisplayName;
        TogetsuItem.clientSkillKeyName = TogetsuClientState::getSkillKeyDisplayName;
        TogetsuItem.clientFuseKeyName = TogetsuClientState::getFuseKeyDisplayName;
        TogetsuItem.clientColorKeyName = TogetsuClientState::getColorKeyDisplayName;

        // Bơm GeoArmorRenderer 3D + selective glowmask cho bộ 4 món Giáp Nightmare
        // Knight (split-sourceSet an toàn 100%)
        NightmareArmorItem.clientRenderProviderFactory = () -> new GeoRenderProvider() {
            private NightmareArmorRenderer renderer;

            @Override
            public <T extends LivingEntity> HumanoidModel<?> getGeoArmorRenderer(
                    @Nullable T livingEntity, ItemStack itemStack, @Nullable EquipmentSlot equipmentSlot,
                    @Nullable HumanoidModel<T> original) {
                if (this.renderer == null) {
                    this.renderer = new NightmareArmorRenderer();
                }
                return this.renderer;
            }
        };

        // Bơm GeoArmorRenderer 3D + AutoGlowingGeoLayer chọn lọc cho bộ 4 món Giáp
        // Cinder Dragon
        CinderDragonArmorItem.clientRenderProviderFactory = () -> new GeoRenderProvider() {
            private CinderDragonArmorRenderer renderer;

            @Override
            public <T extends LivingEntity> HumanoidModel<?> getGeoArmorRenderer(
                    @Nullable T livingEntity, ItemStack itemStack, @Nullable EquipmentSlot equipmentSlot,
                    @Nullable HumanoidModel<T> original) {
                if (this.renderer == null) {
                    this.renderer = new CinderDragonArmorRenderer();
                }
                return this.renderer;
            }
        };

        // Bơm GeoArmorRenderer 3D + AutoGlowingGeoLayer chọn lọc cho bộ 4 món Giáp
        // Spirit Hydra
        SpiritHydraArmorItem.clientRenderProviderFactory = () -> new GeoRenderProvider() {
            private SpiritHydraArmorRenderer renderer;

            @Override
            public <T extends LivingEntity> HumanoidModel<?> getGeoArmorRenderer(
                    @Nullable T livingEntity, ItemStack itemStack, @Nullable EquipmentSlot equipmentSlot,
                    @Nullable HumanoidModel<T> original) {
                if (this.renderer == null) {
                    this.renderer = new SpiritHydraArmorRenderer();
                }
                return this.renderer;
            }
        };

        // Bơm GeoArmorRenderer 3D + Emissive Layer chọn lọc cho bộ 4 món Giáp Cerberus
        CerberusArmorItem.clientRenderProviderFactory = () -> new GeoRenderProvider() {
            private CerberusArmorRenderer renderer;

            @Override
            public <T extends LivingEntity> HumanoidModel<?> getGeoArmorRenderer(
                    @Nullable T livingEntity, ItemStack itemStack, @Nullable EquipmentSlot equipmentSlot,
                    @Nullable HumanoidModel<T> original) {
                if (this.renderer == null) {
                    this.renderer = new CerberusArmorRenderer();
                }
                return this.renderer;
            }
        };

        // Hiển thị ngay mô tả % rõ ràng trên Sách Enchant, Dual Knife, Nightmare
        // Knight, Cinder Dragon, Spirit Hydra & Cerberus Armor
        ItemTooltipCallback.EVENT.register(DualBladeTooltipHandler::onItemTooltip);
        ItemTooltipCallback.EVENT.register(NightmareArmorTooltipHandler::onItemTooltip);
        ItemTooltipCallback.EVENT.register(CinderDragonArmorTooltipHandler::onItemTooltip);
        ItemTooltipCallback.EVENT.register(SpiritHydraArmorTooltipHandler::onItemTooltip);
        ItemTooltipCallback.EVENT.register(CerberusArmorTooltipHandler::onItemTooltip);

        // Render vệt kiếm thư pháp đôi Catmull-Rom (`DualBladeTrailRenderer`), Song
        // Nguyệt (`TogetsuVfxRenderer`) & Excalibur (`ExcaliburVfxRenderer`)
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            DualBladeTrailRenderer.renderWorld(context, DualBladeAnimManager.getClientTick());
            TogetsuVfxRenderer.renderWorld(context, TogetsuAnimManager.getClientTick());
            ExcaliburVfxRenderer.renderWorld(context, ExcaliburAnimManager.getClientTick());
            KatanaVfxRenderer.renderWorld(context, KatanaAnimManager.getClientTick());
            CinderDragonVfxRenderer.renderWorld(context, KatanaAnimManager.getClientTick());
            FenrirVfxRenderer.renderWorld(context, KatanaAnimManager.getClientTick());
            SpiritHydraVfxRenderer.renderWorld(context, KatanaAnimManager.getClientTick());
            JormungandrVfxRenderer.renderAll(context, KatanaAnimManager.getClientTick());
            LeviathanVfxRenderer.renderAll(context, KatanaAnimManager.getClientTick());
            CerberusVfxRenderer.renderAll(context, KatanaAnimManager.getClientTick());
            NightmareVfxRenderer.renderAll(context, KatanaAnimManager.getClientTick());
            CyclopsVfxRenderer.renderAll(context, KatanaAnimManager.getClientTick());
            SeaWeaponsVfxRenderer.renderWorld(context, SeaWeaponsAnimManager.getClientTick());
            MuramasaVfxRenderer.renderWorld(context, MuramasaAnimManager.getClientTick());
            CrimsonPolearmVfxRenderer.renderWorld(context, CrimsonPolearmAnimManager.getClientTick());
            KiritoVfxRenderer.renderWorld(context, NightSkyMixinBridge.getClientTick());
            WezaemonArenaBarrierRenderer.renderWorld(context, NightSkyMixinBridge.getClientTick());
        });

        ClientPlayNetworking.registerGlobalReceiver(TogetsuSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        TogetsuClientState.handleSyncPayload(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(ExcaliburSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        ExcaliburClientState.handleSyncPayload(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(ExcaliburPassiveSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> ExcaliburClientState.handlePassiveSync(payload)));

        ClientPlayNetworking.registerGlobalReceiver(KatanaSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        KatanaClientState.handleSyncPayload(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(SeaWeaponsSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        SeaWeaponsClientState.handleSyncPayload(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(MuramasaSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        MuramasaClientState.handleSyncPayload(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(CrimsonPolearmSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        CrimsonPolearmClientState.handleSyncPayload(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(CerberusArmorSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        CerberusArmorClientState.handleSyncPayload(context.client().level, payload);
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(NightSkySyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        NightSkyClientState.handleSyncPayload(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(BlueRoseSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        BlueRoseClientState.handleSyncPayload(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(KiritoSkillVfxPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        KiritoVfxRenderer.handlePayload(context.client().level, payload,
                                NightSkyMixinBridge.getClientTick());
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(WezaemonArenaSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> WezaemonArenaClientState.handleSync(payload)));
        ClientPlayNetworking.registerGlobalReceiver(DualBladeComboPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        DualBladeClientState.handleComboPayload(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(DualBladeVfxPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        DualBladeClientState.handleVfxPayload(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(ScreenShakePayload.TYPE, (payload, context) -> context.client()
                .execute(() -> ClientRpgState.triggerShake(payload.intensity(), payload.durationTicks())));

        ClientPlayNetworking.registerGlobalReceiver(JormungandrPathSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null
                            && context.client().level
                                    .getEntity(payload.entityId()) instanceof JormungandrBossEntity jorm) {
                        jorm.applyClientPathSync(payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(JormungandrVfxPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        JormungandrVfxRenderer.handlePayload(context.client().level, payload, KatanaAnimManager.getClientTick());
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(NightmareVfxPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        NightmareVfxRenderer.handlePayload(context.client().level, payload, KatanaAnimManager.getClientTick());
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(HydraVfxPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        SpiritHydraVfxRenderer.handlePayload(context.client().level, payload, KatanaAnimManager.getClientTick());
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(LeviathanVfxPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        LeviathanVfxRenderer.handlePayload(context.client().level, payload, KatanaAnimManager.getClientTick());
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(CerberusVfxPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        CerberusVfxRenderer.handlePayload(context.client().level, payload, KatanaAnimManager.getClientTick());
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(CinderDragonVfxPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        spawnClientCinderDragonVfx(context.client().level, payload);
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(FenrirVfxPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        FenrirVfxRenderer.handlePayload(context.client().level, payload, KatanaAnimManager.getClientTick());
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(CyclopsVfxPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    if (context.client().level != null) {
                        CyclopsVfxRenderer.handlePayload(context.client().level, payload, KatanaAnimManager.getClientTick());
                    }
                }));

        // Smooth Damped Boss-Impact Camera Screen Shake + Dual Blade Hold-to-Slash &
        // Bleeding Droplets
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level != lastClientLevel) {
                if (lastClientLevel != null) {
                    clearAllClientVfx();
                }
                lastClientLevel = client.level;
            }
            DualBladeClientState.tickClient(client);
            TogetsuClientState.tickClient(client);
            ExcaliburClientState.tickClient(client);
            KatanaClientState.tickClient(client);
            SeaWeaponsClientState.tickClient(client);
            MuramasaClientState.tickClient(client);
            CrimsonPolearmClientState.tickClient(client);
            NightSkyClientState.tickClient(client);
            BlueRoseClientState.tickClient(client);
            CerberusArmorClientState.tickClient(client);

            LocalPlayer player = client.player;
            if (player == null || client.isPaused() || client.level == null)
                return;

            if (ClientRpgState.shakeTicks > 0) {
                float frac = (float) ClientRpgState.shakeTicks / Math.max(1, ClientRpgState.shakeMaxTicks);
                float amp = ClientRpgState.shakeIntensity * frac * 0.95f;
                float t = player.tickCount * 2.1f;
                float dYaw = Mth.sin(t * 1.7f) * amp;
                float dPitch = Mth.cos(t * 2.3f) * amp * 0.7f;
                player.setYRot(player.getYRot() + dYaw);
                player.setXRot(Mth.clamp(player.getXRot() + dPitch, -89.5f, 89.5f));
                ClientRpgState.shakeTicks--;
            }
        });
    }

    /**
     * Render VFX tối giản sắc nét & vòng phép thuật 2D kiểu Fairy Tail cho Boss Cinder Dragon qua `CinderDragonVfxRenderer`
     * (không khói bụi rườm rà che màn hình).
     */
    private static void spawnClientCinderDragonVfx(ClientLevel level, CinderDragonVfxPayload p) {
        CinderDragonVfxRenderer.handlePayload(level, p, KatanaAnimManager.getClientTick());

        float mult = CinderDragonConfig.get().getEffectiveParticleMultiplier();
        if (mult <= 0.01f)
            return;

        RandomSource rng = level.random;
        if (p.kind() == CinderDragonVfxPayload.KIND_FIRE_PATCH) {
            int count = Math.max(2, Math.round(4 * mult));
            for (int i = 0; i < count; i++) {
                level.addParticle(ParticleTypes.FLAME,
                        p.x() + (rng.nextDouble() - 0.5) * p.radius() * 1.4,
                        p.y() + 0.12,
                        p.z() + (rng.nextDouble() - 0.5) * p.radius() * 1.4,
                        0.0, 0.03, 0.0);
            }
        }
    }
}
