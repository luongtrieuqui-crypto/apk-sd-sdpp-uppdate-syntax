#include <stdio.h>
#include "bus.h"
#include "modules.h"

/* Save nhận tin rồi phát cho mọi module mà nó được nối tới (một-nhiều) */
void save_handle(Bus *bus, const Message *msg) {
    printf("[Save] nhan tu %s: %s\n", msg->from, msg->text);
    bus_broadcast(bus, "Save", msg->text);
}
