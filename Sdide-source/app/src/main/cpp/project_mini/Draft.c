#include <stdio.h>
#include "bus.h"
#include "modules.h"

void draft_handle(Bus *bus, const Message *msg) {
    (void)bus;
    printf("[Draft] nhan tu %s: %s\n", msg->from, msg->text);
}
