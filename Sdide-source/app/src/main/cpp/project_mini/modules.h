#ifndef MODULES_H
#define MODULES_H
#include "bus.h"

/* Mỗi module một hàm nhận tin. Thân hàm nằm trong <Module>/<Module>.c */
void bin_trash_handle(Bus *bus, const Message *msg);
void connection_handle(Bus *bus, const Message *msg);
void document_handle(Bus *bus, const Message *msg);
void draft_handle(Bus *bus, const Message *msg);
void source_handle(Bus *bus, const Message *msg);
void code_handle(Bus *bus, const Message *msg);
void environment_handle(Bus *bus, const Message *msg);
void run_handle(Bus *bus, const Message *msg);
void save_handle(Bus *bus, const Message *msg);

#endif
