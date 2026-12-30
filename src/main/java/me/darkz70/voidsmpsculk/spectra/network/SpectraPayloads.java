package me.darkz70.voidsmpsculk.spectra.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Сетевые пакеты «Власти Спектры» (современный Fabric CustomPayload API).
 *
 * C2S {@link MenuActionPayload} — одно универсальное действие из меню:
 *   action: "open_menu" | "set_base" | "rts_mode" | "rts_exit" | "set_target" | "retreat_here"
 *         | "create_soldier" | "equip" | "create_regiment" | "rename_regiment"
 *         | "toggle_regiment" | "assign" | "summon_legion" | "summon_regiment" | "summon_soldier"
 *   a, b: числовые аргументы (id бойца/полка, режим, tier, entityId цели)
 *   text: имя полка и т.п.
 *
 * S2C {@link MenuSnapshotPayload} — снимок армии для обновления экранов.
 */
public final class SpectraPayloads {

    public static final String MOD_ID = "voidspectra";

    private SpectraPayloads() {}

    public static void registerTypes() {
        PayloadTypeRegistry.playC2S().register(MenuActionPayload.ID, MenuActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MenuSnapshotPayload.ID, MenuSnapshotPayload.CODEC);
    }

    // ---------------- C2S: действие из меню ----------------

    public record MenuActionPayload(String action, int a, int b, int c, String text) implements CustomPayload {

        public static final CustomPayload.Id<MenuActionPayload> ID =
                new CustomPayload.Id<>(Identifier.of(MOD_ID, "menu_action"));

        public static final PacketCodec<PacketByteBuf, MenuActionPayload> CODEC =
                PacketCodec.of(MenuActionPayload::write, MenuActionPayload::new);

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

        private void write(PacketByteBuf buf) {
            buf.writeString(action, 64);
            buf.writeInt(a);
            buf.writeInt(b);
            buf.writeInt(c);
            buf.writeString(text == null ? "" : text, 64);
        }

        private MenuActionPayload(PacketByteBuf buf) {
            this(buf.readString(64), buf.readInt(), buf.readInt(), buf.readInt(), buf.readString(64));
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    // ---------------- S2C: снимок армии ----------------

    public record MenuSnapshotPayload(SpectraSnapshot snapshot) implements CustomPayload {

        public static final CustomPayload.Id<MenuSnapshotPayload> ID =
                new CustomPayload.Id<>(Identifier.of(MOD_ID, "menu_snapshot"));

        public static final PacketCodec<PacketByteBuf, MenuSnapshotPayload> CODEC =
                PacketCodec.of(MenuSnapshotPayload::write, MenuSnapshotPayload::new);

        private void write(PacketByteBuf buf) {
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
            buf.writeBoolean(s.hasBase);

            buf.writeInt(s.regiments.size());
            for (SpectraSnapshot.RegimentView r : s.regiments) {
                buf.writeInt(r.id);
                buf.writeString(r.name, 64);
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
            }
        }

        private MenuSnapshotPayload(PacketByteBuf buf) {
            this(read(buf));
        }

        private static SpectraSnapshot read(PacketByteBuf buf) {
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
            s.hasBase = buf.readBoolean();

            int rc = buf.readInt();
            for (int i = 0; i < rc; i++) {
                SpectraSnapshot.RegimentView r = new SpectraSnapshot.RegimentView();
                r.id = buf.readInt();
                r.name = buf.readString(64);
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
                s.soldiers.add(v);
            }
            return s;
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }
}
