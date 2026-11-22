#include <stdio.h>
#include <string.h>
#include "bus.h"
#include "modules.h"

static void bao(const char *viec, int kq) {
    printf("   -> %s: %s (ma %d)\n", viec, kq == BUS_OK ? "OK" : "KHONG GUI DUOC", kq);
}

int main(int argc, char **argv) {
    const char *root = (argc > 1) ? argv[1] : ".";
    Bus bus;
    bus_init(&bus);

    /* 1. Nạp module từ .id */
    if (bus_load(&bus, root) != BUS_OK) return 1;
    printf("Da nap %d module\n", bus.n_mod);

    /* 2. Gắn hàm xử lý cho từng module (C không tự tìm hàm theo tên, phải gắn tay) */
    bus_attach(&bus, "Bin_Trash",   bin_trash_handle);
    bus_attach(&bus, "Connection",  connection_handle);
    bus_attach(&bus, "Document",    document_handle);
    bus_attach(&bus, "Draft",       draft_handle);
    bus_attach(&bus, "Source",      source_handle);
    bus_attach(&bus, "Code",        code_handle);
    bus_attach(&bus, "Environment", environment_handle);
    bus_attach(&bus, "Run",         run_handle);
    bus_attach(&bus, "Save",        save_handle);

    /* 3. Nạp liên kết */
    if (bus_load_links(&bus, root) != BUS_OK) return 1;
    printf("Da nap %d lien ket\n\n", bus.n_link);

    /* ===== Kiểm tra kết nối ===== */
    printf("Thu 1: Draft -> Document (co noi, se chay day chuyen Document->Save->Source/Bin_Trash)\n");
    bao("Draft->Document", bus_send(&bus, "Draft", "Document", "ban nhap so 1"));

    printf("\nThu 2: Run -> Draft (khong co lien ket, phai bi tu choi)\n");
    bao("Run->Draft", bus_send(&bus, "Run", "Draft", "xin chao"));

    printf("\nThu 3: Run broadcast\n");
    int n = bus_broadcast(&bus, "Run", "bat dau chay");
    printf("   -> Run da gui toi %d noi\n", n);

    return 0;
}
