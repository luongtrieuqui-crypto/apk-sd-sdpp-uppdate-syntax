#include <stdio.h>
#include "bus.h"
#include "modules.h"

/* Document nhận tin rồi chuyển tiếp sang Save: ví dụ một chuỗi kết nối thật */
void document_handle(Bus *bus, const Message *msg) {
    printf("[Document] nhan tu %s: %s\n", msg->from, msg->text);
    bus_send(bus, "Document", "Save", msg->text);
}
