#include <stdio.h>
#include "bus.h"
#include "modules.h"

void source_handle(Bus *bus, const Message *msg) {
    (void)bus;
    printf("[Source] nhan tu %s: %s\n", msg->from, msg->text);
    
}
