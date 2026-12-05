package com.abyssalrpg.client.anim.nightsky;

import net.minecraft.util.Mth;

/**
 * Bộ đánh giá chuyển động Kiếm Thuật Đen (**Night-Sky Blade — SAO
 * Alicization**) chuẩn **0% Rung (`AGENTS.md`)**:
 * - Không cộng dao động hình sin `Mth.sin(...)` vào `sprintPose` hay `idlePose`
 * (0% rung vũ khí).
 * - Đã kiểm định toàn bộ biên độ `deltaWeaponPitch` cho lưỡi `39.0px` (`scale
 * 0.78f`) để 0% cắm xuyên mặt đất
 * và **Hit 5 Vorpal Strike** đâm ngang chính diện tầm ngực chuẩn xác!
 */
public final class NightSkyMotionEvaluator {
        private NightSkyMotionEvaluator() {
        }

        /**
         * Zero-Jitter Sprint Pose: nghiêng người thanh thoát chắc tay, không dao động
         * sin rung lưỡi kiếm!
         */
        public static NightSkyPoseFrame sprintPose(float stridePhaseRad) {
                return NightSkyPoseFrame.ofDegrees(
                                -1.6f,
                                22.0f, -12.0f, 0.0f,
                                -18.0f, 12.0f,
                                24.0f, -12.0f, 20.0f, -22.0f,
                                -16.0f, 12.0f, -18.0f, -34.0f,
                                0.0f, 0.0f, 3.0f,
                                0.0f, 0.0f, -3.0f,
                                -14.0f, 0.0f, 0.0f);
        }

        public static NightSkyPoseFrame airbornePose(float verticalVelocity) {
                if (verticalVelocity >= 0.0f) {
                        return NightSkyPoseFrame.ofDegrees(
                                        -0.3f, 10.0f, -10.0f, 0.0f, -8.0f, 10.0f,
                                        -40.0f, -16.0f, 22.0f, -44.0f,
                                        -18.0f, 16.0f, -20.0f, -42.0f,
                                        -30.0f, 8.0f, 10.0f, 14.0f, -8.0f, -10.0f,
                                        -10.0f, 0.0f, 0.0f);
                }
                return NightSkyPoseFrame.ofDegrees(
                                -0.6f, 14.0f, -12.0f, 0.0f, -11.0f, 12.0f,
                                -16.0f, -18.0f, 28.0f, -28.0f,
                                10.0f, 18.0f, -24.0f, -28.0f,
                                -16.0f, 10.0f, 12.0f, 22.0f, -10.0f, -12.0f,
                                12.0f, 0.0f, -6.0f);
        }

        public static NightSkyPoseFrame sneakPose() {
                return NightSkyPoseFrame.ofDegrees(
                                -2.8f, 20.0f, -16.0f, 2.0f, -16.0f, 16.0f,
                                -24.0f, -14.0f, 20.0f, -48.0f,
                                -8.0f, 14.0f, -18.0f, -46.0f,
                                -32.0f, 10.0f, 12.0f, 24.0f, -10.0f, -12.0f,
                                8.0f, 0.0f, 0.0f);
        }

        /**
         * Tư thế đỡ kiếm Hold RMB ở F5: nâng lưỡi kiếm chéo chắn ngang trước ngực (từ
         * hông phải chéo lên vai trái), đầu thẳng 0°.
         */
        public static NightSkyPoseFrame guardPose() {
                return NightSkyPoseFrame.ofDegrees(
                                -1.4f,
                                10.0f, -18.0f, 1.5f,
                                -8.0f, 18.0f,
                                -56.0f, 40.0f, -22.0f, -58.0f,
                                -22.0f, 16.0f, -14.0f, -42.0f,
                                -20.0f, 8.0f, 9.0f,
                                20.0f, -8.0f, -9.0f,
                                26.0f, -24.0f, -78.0f);
        }

        /**
         * Tư thế tra kiếm vào vỏ xanh navy bên hông trái: vai thả lỏng tự nhiên, tay
         * trái đặt nhẹ gần vỏ kiếm.
         */
        public static NightSkyPoseFrame sheathedPose() {
                return NightSkyPoseFrame.ofDegrees(
                                -0.2f,
                                3.0f, -6.0f, 0.0f,
                                -2.0f, 6.0f,
                                -4.0f, -4.0f, 6.0f, -10.0f,
                                -10.0f, 8.0f, -6.0f, -24.0f,
                                -6.0f, 3.0f, 3.0f,
                                6.0f, -3.0f, -3.0f,
                                0.0f, 0.0f, 0.0f);
        }

        public static NightSkyPoseFrame evaluate(
                        NightSkyActionType activeAction,
                        float actionProgress,
                        float sprintBlend,
                        float airBlend,
                        float sneakBlend,
                        float verticalVelocity,
                        float continuousTimeSec) {
                return evaluate(activeAction, actionProgress, sprintBlend, airBlend, sneakBlend,
                                0.0f, 0.0f, verticalVelocity, continuousTimeSec);
        }

        public static NightSkyPoseFrame evaluate(
                        NightSkyActionType activeAction,
                        float actionProgress,
                        float sprintBlend,
                        float airBlend,
                        float sneakBlend,
                        float guardBlend,
                        float sheatheBlend,
                        float verticalVelocity,
                        float continuousTimeSec) {
                NightSkyPoseFrame base = NightSkyStance.idlePose();
                if (sheatheBlend > 0.001f) {
                        base = NightSkyPoseFrame.lerp(base, sheathedPose(), smoothStep(sheatheBlend));
                }
                if (sneakBlend > 0.001f) {
                        base = NightSkyPoseFrame.lerp(base, sneakPose(), smoothStep(sneakBlend));
                }
                if (sprintBlend > 0.001f && sheatheBlend < 0.85f) {
                        base = NightSkyPoseFrame.lerp(base, sprintPose(0.0f),
                                        smoothStep(sprintBlend) * (1.0f - sheatheBlend * 0.7f));
                }
                if (airBlend > 0.001f && sheatheBlend < 0.85f) {
                        base = NightSkyPoseFrame.lerp(base, airbornePose(verticalVelocity),
                                        smoothStep(airBlend) * (1.0f - sheatheBlend * 0.7f));
                }
                if (guardBlend > 0.001f) {
                        base = NightSkyPoseFrame.lerp(base, guardPose(), smoothStep(guardBlend));
                }

                if (activeAction == null || actionProgress <= 0.0f || actionProgress >= 1.0f) {
                        return base;
                }
                return evalAction(base, activeAction, actionProgress);
        }

        private static NightSkyPoseFrame evalAction(NightSkyPoseFrame base, NightSkyActionType action, float t) {
                return switch (action) {
                        // 1. Vertical (Bổ chéo trên xuống — kẹp ground-safe `rightArmX=-18°,
                        // deltaPitch=44°` -> 0% cắm đất!)
                        case ATTACK_1 -> blendHit(base,
                                        NightSkyPoseFrame.ofDegrees(-0.6f, 4.0f, 18.0f, -3.0f, -3.0f, -18.0f,
                                                        -112.0f, -16.0f, 22.0f, -46.0f, 14.0f, 14.0f, -20.0f, -28.0f,
                                                        -16.0f, 8.0f, 8.0f, 16.0f, -8.0f, -8.0f, -18.0f, 0.0f, 8.0f),
                                        NightSkyPoseFrame.ofDegrees(-1.6f, 18.0f, -26.0f, 5.0f, -15.0f, 26.0f,
                                                        -18.0f, 24.0f, -10.0f, -18.0f, 24.0f, 18.0f, -24.0f, -22.0f,
                                                        -24.0f, 8.0f, 9.0f, 22.0f, -10.0f, -9.0f, 44.0f, 10.0f, -24.0f),
                                        t, 0.22f, 0.48f, 0.48f);

                        // 2. Horizontal (Chém ngang tầm ngực siêu nhanh)
                        case ATTACK_2 -> blendHit(base,
                                        NightSkyPoseFrame.ofDegrees(-1.4f, 12.0f, -24.0f, 4.0f, -10.0f, 24.0f,
                                                        -22.0f, 22.0f, -8.0f, -32.0f, 16.0f, 16.0f, -22.0f, -28.0f,
                                                        -18.0f, 8.0f, 8.0f, 18.0f, -8.0f, -8.0f, 18.0f, -10.0f, -16.0f),
                                        NightSkyPoseFrame.ofDegrees(-1.2f, 10.0f, 26.0f, -5.0f, -8.0f, -26.0f,
                                                        -52.0f, -26.0f, 28.0f, -22.0f, 22.0f, 14.0f, -24.0f, -24.0f,
                                                        -18.0f, 8.0f, 8.0f, 20.0f, -8.0f, -8.0f, 44.0f, 14.0f, 28.0f),
                                        t, 0.22f, 0.48f, 0.48f);

                        // 3. Slant (Hất chéo ngược từ dưới-phải lên trên-trái)
                        case ATTACK_3 -> blendHit(base,
                                        NightSkyPoseFrame.ofDegrees(-1.6f, 14.0f, 22.0f, -4.0f, -11.0f, -22.0f,
                                                        12.0f, -18.0f, 26.0f, -42.0f, 12.0f, 16.0f, -22.0f, -30.0f,
                                                        -20.0f, 8.0f, 8.0f, 20.0f, -8.0f, -8.0f, 24.0f, 0.0f, -12.0f),
                                        NightSkyPoseFrame.ofDegrees(-0.8f, 6.0f, -24.0f, 4.5f, -5.0f, 24.0f,
                                                        -92.0f, 20.0f, -6.0f, -20.0f, 24.0f, 18.0f, -26.0f, -24.0f,
                                                        -16.0f, 8.0f, 8.0f, 18.0f, -8.0f, -8.0f, -16.0f, -10.0f, 20.0f),
                                        t, 0.24f, 0.50f, 0.50f);

                        // 4. Sonic Leap (Lao người bổ xoáy chéo — kẹp ground-safe `deltaPitch=52°`)
                        case ATTACK_4 -> blendHit(base,
                                        NightSkyPoseFrame.ofDegrees(-1.8f, 16.0f, 24.0f, -4.0f, -13.0f, -24.0f,
                                                        -76.0f, -22.0f, 30.0f, -52.0f, -12.0f, 18.0f, -22.0f, -38.0f,
                                                        -22.0f, 8.0f, 9.0f, 22.0f, -8.0f, -9.0f, -20.0f, 0.0f, 16.0f),
                                        NightSkyPoseFrame.ofDegrees(-2.2f, 24.0f, -28.0f, 5.5f, -20.0f, 28.0f,
                                                        -28.0f, 24.0f, -10.0f, -16.0f, 28.0f, 20.0f, -28.0f, -22.0f,
                                                        -28.0f, 8.0f, 10.0f, 26.0f, -10.0f, -10.0f, 52.0f, 12.0f,
                                                        -30.0f),
                                        t, 0.24f, 0.50f, 0.50f);

                        // 5. Vorpal Strike (Co người nén lực -> phóng đâm xuyên chính diện tầm ngực +
                        // hit-stop 0.07s + recoil!)
                        case ATTACK_5 -> blendHitWithRecoil(base,
                                        NightSkyPoseFrame.ofDegrees(-2.0f, 16.0f, 26.0f, -4.0f, -13.0f, -26.0f,
                                                        20.0f, -14.0f, 22.0f, -64.0f, -28.0f, 18.0f, -18.0f, -48.0f,
                                                        -24.0f, 10.0f, 10.0f, 24.0f, -10.0f, -10.0f, 16.0f, 0.0f, 0.0f),
                                        NightSkyPoseFrame.ofDegrees(-2.4f, 28.0f, -26.0f, 5.0f, -23.0f, 26.0f,
                                                        -82.0f, 4.0f, 6.0f, -8.0f, 28.0f, 20.0f, -28.0f, -24.0f,
                                                        -32.0f, 8.0f, 10.0f, 30.0f, -10.0f, -10.0f, 74.0f, 0.0f, 0.0f),
                                        NightSkyPoseFrame.ofDegrees(-1.4f, 14.0f, -18.0f, 2.5f, -11.0f, 18.0f,
                                                        -32.0f, -12.0f, 18.0f, -30.0f, 14.0f, 12.0f, -18.0f, -26.0f,
                                                        -20.0f, 8.0f, 9.0f, 18.0f, -8.0f, -9.0f, 18.0f, 0.0f, 0.0f),
                                        t, 0.23f, 0.45f, 0.61f, 0.79f);

                        // Không chiến: Bổ chém từ trên cao (kẹp ground-safe `rightArmX=-22°,
                        // deltaPitch=54°`)
                        case AIR_SLASH -> blendHit(base,
                                        NightSkyPoseFrame.ofDegrees(0.6f, -16.0f, 0.0f, 0.0f, 13.0f, 0.0f,
                                                        -132.0f, -12.0f, 18.0f, -40.0f, -34.0f, 16.0f, -22.0f, -40.0f,
                                                        -34.0f, 8.0f, 10.0f, -22.0f, -8.0f, -10.0f, -24.0f, 0.0f, 0.0f),
                                        NightSkyPoseFrame.ofDegrees(-1.6f, 30.0f, -10.0f, 0.0f, -24.0f, 10.0f,
                                                        -22.0f, 12.0f, 10.0f, -16.0f, 22.0f, 18.0f, -26.0f, -24.0f,
                                                        -20.0f, 10.0f, 12.0f, 24.0f, -10.0f, -12.0f, 54.0f, 0.0f,
                                                        -10.0f),
                                        t, 0.25f, 0.50f, 0.50f);

                        // Lao lướt đâm thẳng (kẹp thẳng trục `rightArmY=4°, deltaPitch=70°`)
                        case DASH_THRUST -> blendHit(base,
                                        NightSkyPoseFrame.ofDegrees(-1.8f, 20.0f, 20.0f, -3.0f, -16.0f, -20.0f,
                                                        18.0f, -14.0f, 22.0f, -58.0f, -20.0f, 16.0f, -20.0f, -42.0f,
                                                        -24.0f, 8.0f, 10.0f, 26.0f, -8.0f, -10.0f, 14.0f, 0.0f, 0.0f),
                                        NightSkyPoseFrame.ofDegrees(-2.2f, 28.0f, -24.0f, 4.0f, -23.0f, 24.0f,
                                                        -80.0f, 4.0f, 6.0f, -8.0f, 28.0f, 20.0f, -28.0f, -22.0f,
                                                        -32.0f, 8.0f, 10.0f, 30.0f, -8.0f, -10.0f, 70.0f, 0.0f, 0.0f),
                                        t, 0.23f, 0.50f, 0.50f);

                        // Bật ngồi hất kiếm lên
                        case CROUCH_UPPERCUT -> blendHit(base,
                                        NightSkyPoseFrame.ofDegrees(-3.0f, 22.0f, -16.0f, 2.5f, -18.0f, 16.0f,
                                                        14.0f, -16.0f, 24.0f, -48.0f, -8.0f, 16.0f, -20.0f, -48.0f,
                                                        -34.0f, 12.0f, 12.0f, 26.0f, -12.0f, -12.0f, 22.0f, 0.0f,
                                                        -12.0f),
                                        NightSkyPoseFrame.ofDegrees(0.4f, -8.0f, 16.0f, -2.5f, 6.0f, -16.0f,
                                                        -106.0f, -16.0f, 18.0f, -22.0f, -24.0f, 14.0f, -20.0f, -34.0f,
                                                        -14.0f, 8.0f, 10.0f, 12.0f, -8.0f, -10.0f, -24.0f, 0.0f, 14.0f),
                                        t, 0.24f, 0.52f, 0.52f);

                        // Tuyệt Kỹ 1: Enhance Armament (Night-Sky Absorption — kẹp ground-safe
                        // `deltaPitch=52°`)
                        case WEAPON_ART_1 -> blendHitWithRecoil(base,
                                        NightSkyPoseFrame.ofDegrees(-1.6f, 10.0f, 30.0f, -4.5f, -8.0f, -30.0f,
                                                        -56.0f, -26.0f, 34.0f, -38.0f, -26.0f, 20.0f, -18.0f, -46.0f,
                                                        -22.0f, 10.0f, 10.0f, 20.0f, -10.0f, -10.0f, -18.0f, -12.0f,
                                                        16.0f),
                                        NightSkyPoseFrame.ofDegrees(-2.2f, 20.0f, -34.0f, 6.0f, -17.0f, 34.0f,
                                                        -24.0f, 28.0f, -10.0f, -18.0f, 26.0f, 22.0f, -28.0f, -24.0f,
                                                        -28.0f, 10.0f, 12.0f, 24.0f, -10.0f, -12.0f, 52.0f, 18.0f,
                                                        -30.0f),
                                        NightSkyPoseFrame.ofDegrees(-1.4f, 12.0f, -18.0f, 2.5f, -10.0f, 18.0f,
                                                        -26.0f, -12.0f, 18.0f, -30.0f, 12.0f, 12.0f, -18.0f, -26.0f,
                                                        -18.0f, 8.0f, 9.0f, 18.0f, -8.0f, -9.0f, 14.0f, 0.0f, 0.0f),
                                        t, 0.22f, 0.50f, 0.66f, 0.82f);

                        // Tuyệt Kỹ 2: Release Recollection — Starburst Eclipse (kẹp ground-safe
                        // `rightArmX=-18°, deltaPitch=56°`)
                        case WEAPON_ART_2 -> blendHitWithRecoil(base,
                                        NightSkyPoseFrame.ofDegrees(1.0f, -14.0f, 14.0f, -3.5f, 11.0f, -14.0f,
                                                        -142.0f, -14.0f, 18.0f, -38.0f, -124.0f, 18.0f, -14.0f, -42.0f,
                                                        -30.0f, 8.0f, 10.0f, -18.0f, -8.0f, -10.0f, -28.0f, 0.0f, 0.0f),
                                        NightSkyPoseFrame.ofDegrees(-2.4f, 30.0f, -20.0f, 5.0f, -24.0f, 20.0f,
                                                        -18.0f, 16.0f, 8.0f, -16.0f, -16.0f, 24.0f, -18.0f, -28.0f,
                                                        -32.0f, 10.0f, 12.0f, 28.0f, -10.0f, -12.0f, 56.0f, 0.0f,
                                                        -14.0f),
                                        NightSkyPoseFrame.ofDegrees(-1.4f, 12.0f, -18.0f, 2.5f, -10.0f, 18.0f,
                                                        -26.0f, -12.0f, 18.0f, -30.0f, 12.0f, 12.0f, -18.0f, -26.0f,
                                                        -18.0f, 8.0f, 9.0f, 18.0f, -8.0f, -9.0f, 14.0f, 0.0f, 0.0f),
                                        t, 0.28f, 0.52f, 0.67f, 0.83f);

                        // Thu kiếm về vỏ bên hông trái (đưa tay phải sang miệng vỏ hông trái rồi trượt
                        // lưỡi vào vỏ!)
                        case SHEATHE -> {
                                NightSkyPoseFrame align = NightSkyPoseFrame.ofDegrees(-0.6f, 6.0f, -18.0f, 1.5f, -4.0f,
                                                18.0f,
                                                -42.0f, 44.0f, -18.0f, -52.0f, -18.0f, 12.0f, -10.0f, -34.0f,
                                                -10.0f, 4.0f, 5.0f, 10.0f, -4.0f, -5.0f, 28.0f, 32.0f, -24.0f);
                                NightSkyPoseFrame seated = sheathedPose();
                                yield t < 0.45f
                                                ? NightSkyPoseFrame.lerp(NightSkyStance.idlePose(), align,
                                                                smoothStep(t / 0.45f))
                                                : NightSkyPoseFrame.lerp(align, seated,
                                                                smoothStep((t - 0.45f) / 0.55f));
                        }

                        // Rút kiếm nhanh từ vỏ xanh navy bên hông trái vào thế đứng Kiếm Sĩ Đen!
                        case UNSHEATHE -> {
                                NightSkyPoseFrame reach = NightSkyPoseFrame.ofDegrees(-0.8f, 8.0f, -22.0f, 2.0f, -6.0f,
                                                22.0f,
                                                -38.0f, 46.0f, -16.0f, -54.0f, -18.0f, 12.0f, -10.0f, -34.0f,
                                                -12.0f, 5.0f, 6.0f, 12.0f, -5.0f, -6.0f, 24.0f, 28.0f, -20.0f);
                                yield t < 0.35f
                                                ? NightSkyPoseFrame.lerp(sheathedPose(), reach, smoothStep(t / 0.35f))
                                                : NightSkyPoseFrame.lerp(reach, NightSkyStance.idlePose(),
                                                                easeOutExpo((t - 0.35f) / 0.65f));
                        }

            // Phản lực gạt đòn khi Parry thành công!
            case PARRY_DEFLECT -> blendHit(guardPose(),
                    NightSkyPoseFrame.ofDegrees(-1.8f, 10.0f, 14.0f, -3.5f, -8.0f, -14.0f,
                            -82.0f, -18.0f, 18.0f, -34.0f, -12.0f, 22.0f, -20.0f, -34.0f,
                            -22.0f, 8.0f, 9.0f, 22.0f, -8.0f, -9.0f, -26.0f, -18.0f, -22.0f),
                    guardPose(), t, 0.25f, 0.60f, 0.72f);

            case DOUBLE_CIRCULAR, STARBURST_STREAM, THE_ECLIPSE,
                 DUAL_1, DUAL_2, DUAL_3, DUAL_4, DUAL_5,
                 DUAL_6, DUAL_7, DUAL_8, DUAL_9, DUAL_10 -> base;
        };
    }

        private static NightSkyPoseFrame blendHit(
                        NightSkyPoseFrame base, NightSkyPoseFrame windup, NightSkyPoseFrame strike,
                        float t, float windupEnd, float strikeEnd, float holdEnd) {
                if (t <= windupEnd) {
                        return NightSkyPoseFrame.lerp(base, windup, smoothStep(t / windupEnd));
                }
                if (t <= strikeEnd) {
                        return NightSkyPoseFrame.lerp(windup, strike,
                                        easeOutExpo((t - windupEnd) / (strikeEnd - windupEnd)));
                }
                if (t <= holdEnd) {
                        return strike;
                }
                return NightSkyPoseFrame.lerp(strike, base, easeInOutSine((t - holdEnd) / (1.0f - holdEnd)));
        }

        private static NightSkyPoseFrame blendHitWithRecoil(
                        NightSkyPoseFrame base, NightSkyPoseFrame windup, NightSkyPoseFrame strike,
                        NightSkyPoseFrame recoil,
                        float t, float windupEnd, float strikeEnd, float holdEnd, float recoilEnd) {
                if (t <= windupEnd) {
                        return NightSkyPoseFrame.lerp(base, windup, smoothStep(t / windupEnd));
                }
                if (t <= strikeEnd) {
                        return NightSkyPoseFrame.lerp(windup, strike,
                                        easeOutExpo((t - windupEnd) / (strikeEnd - windupEnd)));
                }
                if (t <= holdEnd) {
                        return strike;
                }
                if (t <= recoilEnd) {
                        return NightSkyPoseFrame.lerp(strike, recoil,
                                        smoothStep((t - holdEnd) / (recoilEnd - holdEnd)));
                }
                return NightSkyPoseFrame.lerp(recoil, base, easeInOutSine((t - recoilEnd) / (1.0f - recoilEnd)));
        }

        public static float smoothStep(float x) {
                float t = Mth.clamp(x, 0.0f, 1.0f);
                return t * t * (3.0f - 2.0f * t);
        }

        public static float easeOutExpo(float x) {
                float t = Mth.clamp(x, 0.0f, 1.0f);
                return t >= 1.0f ? 1.0f : 1.0f - (float) Math.pow(2.0, -10.0 * t);
        }

        public static float easeInOutSine(float x) {
                float t = Mth.clamp(x, 0.0f, 1.0f);
                return -(Mth.cos((float) Math.PI * t) - 1.0f) * 0.5f;
        }
}
