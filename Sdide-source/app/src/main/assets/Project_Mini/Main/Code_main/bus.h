#ifndef BUS_H
#define BUS_H

#define MAX_MOD   16
#define MAX_LINK  64
#define NAME_LEN  32
#define MAX_DEPTH 8   /* chặn vòng lặp vô hạn khi module gửi qua lại */

/* Mã trả về */
#define BUS_OK            0
#define BUS_ERR_FILE     -1
#define BUS_ERR_UNKNOWN  -2   /* tên module không tồn tại */
#define BUS_ERR_NOLINK   -3   /* hai module chưa được nối */
#define BUS_ERR_DEPTH    -4   /* chuỗi chuyển tiếp quá sâu */
#define BUS_ERR_NOHANDLER -5  /* module chưa gắn hàm xử lý */

typedef struct Bus Bus;

typedef struct {
    const char *from;   /* ai gửi */
    const char *text;   /* nội dung */
} Message;

/* Mỗi module viết một hàm kiểu này để nhận tin */
typedef void (*Handler)(Bus *bus, const Message *msg);

typedef struct {
    int     id;               /* đọc từ <Module>/<Module>.id */
    char    name[NAME_LEN];
    Handler handler;          /* gắn bằng bus_attach */
} Module;

typedef struct {
    int from;   /* chỉ số trong mảng mods */
    int to;
} Link;

struct Bus {
    Module mods[MAX_MOD];
    int    n_mod;
    Link   links[MAX_LINK];
    int    n_link;
    int    depth;
};

void bus_init(Bus *b);
int  bus_load(Bus *b, const char *root);        /* đọc all.id và từng <M>/<M>.id */
int  bus_attach(Bus *b, const char *name, Handler h);
int  bus_load_links(Bus *b, const char *root);  /* đọc Config/links.conf */
int  bus_send(Bus *b, const char *from, const char *to, const char *text);
int  bus_broadcast(Bus *b, const char *from, const char *text);  /* trả về số nơi nhận */

#endif
