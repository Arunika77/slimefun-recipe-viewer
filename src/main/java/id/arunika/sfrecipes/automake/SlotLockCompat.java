package id.arunika.sfrecipes.automake;

import net.minecraft.world.inventory.Slot;

import java.lang.reflect.Method;

/**
 * [kunci-slot] Inventory Profiles Next membatalkan Shift + klik pada slot inventori yang dikunci. Untuk klik yang tidak
 * datang dari mouse, ia menebak slotnya dari nomor slot memakai peta layar inventori (36 = hotbar 0), sehingga slot 36 di
 * peti ganda, atau slot 36 di barrel (inventori utama), ikut dianggap terkunci. Selama AutoMake mengklik, slot terakhir
 * diisi slot peti supaya tebakan itu tidak dipakai. AutoMake hanya memindahkan barang yang ada di rencananya.
 */
final class SlotLockCompat {
    private static Object handler;
    private static Method setter;

    static {
        try {
            Class<?> c = Class.forName("org.anti_ad.mc.ipnext.event.LockSlotsHandler");
            handler = c.getField("INSTANCE").get(null);
            setter = c.getMethod("setLastMouseClickSlot", Slot.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            setter = null; // mod itu tidak terpasang, atau versinya berubah
        }
    }

    private SlotLockCompat() {
    }

    static void clicking(Slot slot) {
        if (setter != null) {
            try {
                setter.invoke(handler, slot);
            } catch (ReflectiveOperationException e) {
                setter = null;
            }
        }
    }
}
