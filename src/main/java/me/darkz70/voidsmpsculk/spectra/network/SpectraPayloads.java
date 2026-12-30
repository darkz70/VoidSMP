package me.darkz70.voidsmpsculk.spectra.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Сетевые пакеты «Власти Спектры» (Fabric CustomPayload, mojmap-имена под 26.x).
 *
 * C2S {@link MenuActionPayload} — одно универсальное действие из меню:
 *   action: "open_menu" | "set_base" | "rts_mode" | "rts_exit" | "set_target" | "retreat_here"
 *         | "create_soldier" | "equip" | "create_regiment" | "rename_regiment"
 *         | "toggle_regiment" | "assign" | "summon_legion" | "summon_regiment" | "summon_soldier"
 *   a, b, c: числовые аргументы (id бойца/полка, режим, tier, entityId цели, координаты)
 *   text: имя полка и т.п.
 *
 * S2C {@link MenuSnapshotPayload} — снимок армии для обновления экранов.
 */
public final class SpectraPayloads {

    public static final String MOD_ID = "voidspectra";

    private SpectraPayloads() {}

    public static void registerTypes() {
        // 26.4: PayloadTypeRegistry.serverboundPlay()/clientboundPlay() (javap подтверждён CI).
        PayloadTypeRegistry.serverboundPlay().register(MenuActionPayload.TYPE, MenuActionPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MenuSnapshotPayload.TYPE, MenuSnapshotPayload.STREAM_CODEC);
    }

    // ---------------- C2S: действие из меню ----------------

    public record MenuActionPayload(String action, int a, int b, int c, String text) implements CustomPacketPayload {

        public static final CustomPacketPayload.Type<MenuActionPayload> TYPE =
                new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "menu_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, MenuActionPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buf, payload) -> payload.write(buf),
                        buf -> new MenuActionPayload(buf));

        public MenuActionPayload(String action) {
            this(action, -1, -1, -1, "");
        }

        public MenuActionPayload(String action, int a) {
            this(action, a, -1, -1, "");
        }

        public MenuActionPayload(String action, int a, int b) {
            this(action, a, b, -1, "");
        }

        /** Точка отхода: action + x,y,z. */
        public MenuActionPayload(String action, int x, int y, int z) {
            this(action, x, y, z, "");
        }

        public MenuActionPayload(String action, int a, String text) {
            this(action, a, -1, -1, text == null ? "" : text);
        }

        public MenuActionPayload(String action, String text) {
            this(action, -1, -1, -1, text == null ? "" : text);
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(action, 64);
            buf.writeInt(a);
            buf.writeInt(b);
            buf.writeInt(c);
            buf.writeUtf(text == null ? "" : text, 64);
        }

        private MenuActionPayload(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf(64), buf.readInt(), buf.readInt(), buf.readInt(), buf.readUtf(64));
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ---------------- S2C: снимок армии ----------------

    public record MenuSnapshotPayload(SpectraSnapshot snapshot) implements CustomPacketPayload {

        public static final CustomPacketPayload.Type<MenuSnapshotPayload> TYPE =
                new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "menu_snapshot"));

        public static final StreamCodec<RegistryFriendlyByteBuf, MenuSnapshotPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buf, payload) -> payload.write(buf),
                        buf -> new MenuSnapshotPayload(buf));

        private void write(RegistryFriendlyByteBuf buf) {
            SpectraSnapshot s = snapshot;
            buf.writeBoolean(s.openMain);
            buf.writeInt(s.soldierCount);
            buf.writeInt(s.maxSoldiers);
            buf.writeBoolean(s.generalAlive);
            buf.writeLong(s.generalRespawnRemainingMs);
            buf.writeLong(s.legionCdRemainingMs);
            buf.writeLong(s.totemCdRemainingMs);
            buf.writeBoolean(s.rtsActive);
            buf.writeInt(s.rtsMode);
            buf.writeInt(s.rtsTargetEntityId);
            buf.writeInt(s.escortEntityId);
            buf.writeBoolean(s.hasBase);

            buf.writeInt(s.regiments.size());
            for (SpectraSnapshot.RegimentView r : s.regiments) {
                buf.writeInt(r.id);
                buf.writeUtf(r.name, 64);
                buf.writeBoolean(r.enabled);
                buf.writeBoolean(r.locked);
                buf.writeInt(r.count);
            }
            buf.writeInt(s.soldiers.size());
            for (SpectraSnapshot.SoldierView v : s.soldiers) {
                buf.writeInt(v.id);
                buf.writeBoolean(v.general);
                buf.writeInt(v.tier);
                buf.writeInt(v.regimentId);
                buf.writeBoolean(v.deployed);
                buf.writeUtf(v.name == null ? "" : v.name, 64);
            }
        }

        private MenuSnapshotPayload(RegistryFriendlyByteBuf buf) {
            this(read(buf));
        }

        private static SpectraSnapshot read(RegistryFriendlyByteBuf buf) {
            SpectraSnapshot s = new SpectraSnapshot();
            s.openMain = buf.readBoolean();
            s.soldierCount = buf.readInt();
            s.maxSoldiers = buf.readInt();
            s.generalAlive = buf.readBoolean();
            s.generalRespawnRemainingMs = buf.readLong();
            s.legionCdRemainingMs = buf.readLong();
            s.totemCdRemainingMs = buf.readLong();
            s.rtsActive = buf.readBoolean();
            s.rtsMode = buf.readInt();
            s.rtsTargetEntityId = buf.readInt();
            s.escortEntityId = buf.readInt();
            s.hasBase = buf.readBoolean();

            int rc = buf.readInt();
            for (int i = 0; i < rc; i++) {
                SpectraSnapshot.RegimentView r = new SpectraSnapshot.RegimentView();
                r.id = buf.readInt();
                r.name = buf.readUtf(64);
                r.enabled = buf.readBoolean();
                r.locked = buf.readBoolean();
                r.count = buf.readInt();
                s.regiments.add(r);
            }
            int sc = buf.readInt();
            for (int i = 0; i < sc; i++) {
                SpectraSnapshot.SoldierView v = new SpectraSnapshot.SoldierView();
                v.id = buf.readInt();
                v.general = buf.readBoolean();
                v.tier = buf.readInt();
                v.regimentId = buf.readInt();
                v.deployed = buf.readBoolean();
                v.name = buf.readUtf(64);
                s.soldiers.add(v);
            }
            return s;
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
