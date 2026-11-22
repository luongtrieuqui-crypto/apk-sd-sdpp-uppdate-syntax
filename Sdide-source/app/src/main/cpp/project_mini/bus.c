#include <stdio.h>
#include <string.h>
#include "bus.h"

/* ---------- Hàm phụ: tìm module theo tên, -1 nếu không có ---------- */
static int tim(const Bus *b, const char *name) {
    for (int i = 0; i < b->n_mod; i++)
        if (strcmp(b->mods[i].name, name) == 0) return i;
    return -1;
}

/* Cắt ký tự xuống dòng ở cuối chuỗi */
static void cat_dong(char *s) {
    s[strcspn(s, "\r\n")] = '\0';
}

void bus_init(Bus *b) {
    memset(b, 0, sizeof *b);
}

/* ---------- Nạp module ----------
 * all.id          : mỗi dòng một tên module
 * <M>/<M>.id      : một dòng "<số id> <tên>" */
int bus_load(Bus *b, const char *root) {
    char path[256], line[128];
    snprintf(path, sizeof path, "%s/all.id", root);
    FILE *all = fopen(path, "r");
    if (!all) { fprintf(stderr, "Khong mo duoc %s\n", path); return BUS_ERR_FILE; }

    while (fgets(line, sizeof line, all)) {
        cat_dong(line);
        if (line[0] == '\0' || line[0] == '#') continue;
        if (b->n_mod >= MAX_MOD) break;

        char idpath[512];
        snprintf(idpath, sizeof idpath, "%s/%s/%s.id", root, line, line);
        FILE *f = fopen(idpath, "r");
        if (!f) { fprintf(stderr, "Thieu file %s\n", idpath); fclose(all); return BUS_ERR_FILE; }

        Module *m = &b->mods[b->n_mod];
        char ten[NAME_LEN];
        if (fscanf(f, "%d %31s", &m->id, ten) != 2 || strcmp(ten, line) != 0) {
            fprintf(stderr, "%s sai dinh dang (can: <id> %s)\n", idpath, line);
            fclose(f); fclose(all); return BUS_ERR_FILE;
        }
        fclose(f);
        strcpy(m->name, ten);
        b->n_mod++;
    }
    fclose(all);
    return BUS_OK;
}

int bus_attach(Bus *b, const char *name, Handler h) {
    int i = tim(b, name);
    if (i < 0) return BUS_ERR_UNKNOWN;
    b->mods[i].handler = h;
    return BUS_OK;
}

/* ---------- Nạp liên kết ----------
 * Config/links.conf, mỗi dòng: "A -> B" (A có thể gửi cho B) */
int bus_load_links(Bus *b, const char *root) {
    char path[256], line[128];
    snprintf(path, sizeof path, "%s/Config/links.conf", root);
    FILE *f = fopen(path, "r");
    if (!f) { fprintf(stderr, "Khong mo duoc %s\n", path); return BUS_ERR_FILE; }

    while (fgets(line, sizeof line, f)) {
        cat_dong(line);
        if (line[0] == '\0' || line[0] == '#') continue;

        char a[NAME_LEN], c[NAME_LEN];
        if (sscanf(line, "%31s -> %31s", a, c) != 2) {
            fprintf(stderr, "Dong sai dinh dang: %s\n", line);
            continue;
        }
        int ia = tim(b, a), ic = tim(b, c);
        if (ia < 0 || ic < 0) {
            fprintf(stderr, "Module khong ton tai trong dong: %s\n", line);
            continue;
        }
        if (b->n_link >= MAX_LINK) break;
        b->links[b->n_link].from = ia;
        b->links[b->n_link].to   = ic;
        b->n_link++;
    }
    fclose(f);
    return BUS_OK;
}

static int co_noi(const Bus *b, int from, int to) {
    for (int i = 0; i < b->n_link; i++)
        if (b->links[i].from == from && b->links[i].to == to) return 1;
    return 0;
}

/* ---------- Gửi tin một-một ---------- */
int bus_send(Bus *b, const char *from, const char *to, const char *text) {
    int f = tim(b, from), t = tim(b, to);
    if (f < 0 || t < 0)             return BUS_ERR_UNKNOWN;
    if (!co_noi(b, f, t))           return BUS_ERR_NOLINK;
    if (b->depth >= MAX_DEPTH)      return BUS_ERR_DEPTH;
    if (!b->mods[t].handler)        return BUS_ERR_NOHANDLER;

    Message m = { b->mods[f].name, text };
    b->depth++;
    b->mods[t].handler(b, &m);
    b->depth--;
    return BUS_OK;
}

/* ---------- Gửi tin một-nhiều ---------- */
int bus_broadcast(Bus *b, const char *from, const char *text) {
    int f = tim(b, from);
    if (f < 0) return BUS_ERR_UNKNOWN;

    int dem = 0;
    for (int i = 0; i < b->n_link; i++) {
        if (b->links[i].from != f) continue;
        if (bus_send(b, from, b->mods[b->links[i].to].name, text) == BUS_OK) dem++;
    }
    return dem;
}
