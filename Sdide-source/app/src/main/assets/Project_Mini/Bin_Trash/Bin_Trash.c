#include <stdio.h>
#include "bus.h"
#include "modules.h"

void bin_trash_handle(Bus *bus, const Message *msg) {
    (void)bus;
    printf("[Bin_Trash] nhan tu %s: %s\n", msg->from, msg->text);
}
