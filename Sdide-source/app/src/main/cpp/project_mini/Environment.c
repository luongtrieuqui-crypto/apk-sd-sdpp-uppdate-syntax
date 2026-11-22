#include <stdio.h>
#include "bus.h"
#include "modules.h"

void environment_handle(Bus *bus, const Message *msg) {
    (void)bus;
    printf("[Environment] nhan tu %s: %s\n", msg->from, msg->text);
}
