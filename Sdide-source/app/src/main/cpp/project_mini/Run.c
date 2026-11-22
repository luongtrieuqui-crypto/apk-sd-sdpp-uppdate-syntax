#include <stdio.h>
#include "bus.h"
#include "modules.h"

void run_handle(Bus *bus, const Message *msg) {
    (void)bus;
    printf("[Run] nhan tu %s: %s\n", msg->from, msg->text);
}
