package me.darkz70.quirks.boss;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import me.darkz70.quirks.VoidQuirksPlugin;
import org.bukkit.entity.EntityType;

/**
 * Item 19: прячет реальный тип моба-носителя демонов (Illusioner/Vindicator —
 * см. {@link BossKind#carrierType()}) от игрока, который специально включил в
 * F3+F6 опциональную (по умолчанию выключенную) строку «Targeted Entity» —
 * единственное место, где ванильный Bukkit без пакетной библиотеки не может
 * скрыть настоящий тип сущности. Работает, только если на сервере установлен
 * ProtocolLib ({@code softdepend} в plugin.yml) — вызывается из
 * {@link me.darkz70.quirks.VoidQuirksPlugin#onEnable()} исключительно под
 * проверкой {@code isPluginEnabled("ProtocolLib")}; без него этот класс вообще
 * не загружается, и {@link BossManager} работает как раньше.
 *
 * <p>Подменяет поле типа сущности в исходящем пакете «Spawn Entity» на
 * {@link EntityType#PILLAGER} для всех активных боссов. Pillager выбран как
 * «нейтральный» иллагер с тем же размером хитбокса (0.6×1.95) и без собственных
 * дополнительных полей метаданных сверх базового Raider/Monster/Mob/LivingEntity —
 * то есть минимальный риск рассинхронизации клиента, и при этом он НЕ совпадает
 * ни с одним реально используемым типом-носителем (Illusioner/Vindicator), так
 * что F3 никогда не выдаст настоящий ИИ-тип демона. Сущность и так уже невидима
 * и нема (см. {@link BossManager#spawn}) — эта маскировка касается только
 * отладочного текста F3, а не визуала (им занимается риг).</p>
 */
public final class BossDisguise {

    private BossDisguise() {}

    public static void register(VoidQuirksPlugin plugin, BossManager manager) {
        try {
            ProtocolManager protocol = ProtocolLibrary.getProtocolManager();
            protocol.addPacketListener(new PacketAdapter(plugin, ListenerPriority.NORMAL,
                    PacketType.Play.Server.SPAWN_ENTITY) {
                @Override
                public void onPacketSending(PacketEvent event) {
                    if (manager.active().isEmpty()) return;
                    int entityId;
                    try {
                        entityId = event.getPacket().getIntegers().read(0);
                    } catch (Exception ex) {
                        return;
                    }
                    for (BossFight fight : manager.active().values()) {
                        if (fight.entity.getEntityId() == entityId) {
                            event.getPacket().getEntityTypeModifier().write(0, EntityType.PILLAGER);
                            return;
                        }
                    }
                }
            });
            plugin.getLogger().info("ProtocolLib найден — маскировка типа моба-носителя демонов в F3 включена.");
        } catch (Throwable ex) {
            plugin.getLogger().warning("Не удалось подключить ProtocolLib для маскировки F3 демонов: " + ex.getMessage());
        }
    }
}
