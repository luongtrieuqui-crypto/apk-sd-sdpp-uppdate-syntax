#include <stdio.h>
#include "bus.h"
#include "modules.h"

void code_handle(Bus *bus, const Message *msg) {
    (void)bus;
    printf("[Code] nhan tu %s: %s\n", msg->from, msg->text);
}
