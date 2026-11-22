#include <stdio.h>
#include "bus.h"
#include "modules.h"

void connection_handle(Bus *bus, const Message *msg) {
    (void)bus;
    printf("[Connection] nhan tu %s: %s\n", msg->from, msg->text);
}
