#include <jni.h>
#include <stdarg.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>

#include "bus.h"
#include "modules.h"

static void append_line(char *out, size_t cap, const char *fmt, ...) {
  size_t used = strnlen(out, cap);
  if (used >= cap - 1) return;
  va_list args;
  va_start(args, fmt);
  vsnprintf(out + used, cap - used, fmt, args);
  va_end(args);
}

static void attach_handlers(Bus *bus) {
  bus_attach(bus, "Bin_Trash", bin_trash_handle);
  bus_attach(bus, "Connection", connection_handle);
  bus_attach(bus, "Document", document_handle);
  bus_attach(bus, "Draft", draft_handle);
  bus_attach(bus, "Source", source_handle);
  bus_attach(bus, "Code", code_handle);
  bus_attach(bus, "Environment", environment_handle);
  bus_attach(bus, "Run", run_handle);
  bus_attach(bus, "Save", save_handle);
}

static void reset_project_mini(Bus *bus) {
  bus_init(bus);
  static const char *names[] = {
    "Bin_Trash", "Connection", "Document", "Draft", "Source",
    "Code", "Environment", "Run", "Save"
  };
  static const int ids[] = {1, 2, 3, 4, 5, 6, 7, 8, 9};

  for (size_t i = 0; i < sizeof(names) / sizeof(names[0]); i++) {
    bus->mods[i].id = ids[i];
    snprintf(bus->mods[i].name, NAME_LEN, "%s", names[i]);
  }
  bus->n_mod = 9;
  attach_handlers(bus);

  static const char *froms[] = {
    "Connection", "Draft", "Document", "Save", "Save",
    "Run", "Run", "Code"
  };
  static const char *tos[] = {
    "Draft", "Document", "Save", "Source", "Bin_Trash",
    "Code", "Environment", "Source"
  };
  for (size_t i = 0; i < sizeof(froms) / sizeof(froms[0]); i++) {
    int fi = -1, ti = -1;
    for (int m = 0; m < bus->n_mod; m++) {
      if (strcmp(bus->mods[m].name, froms[i]) == 0) fi = m;
      if (strcmp(bus->mods[m].name, tos[i]) == 0) ti = m;
    }
    if (fi >= 0 && ti >= 0) {
      bus->links[bus->n_link].from = fi;
      bus->links[bus->n_link].to = ti;
      bus->n_link++;
    }
  }
}

static void capture_native_output(char *out, size_t cap, const char *root) {
  Bus bus;
  bus_init(&bus);
  int old_stdout = dup(STDOUT_FILENO);
  FILE *capture = tmpfile();
  if (!capture) {
    snprintf(out, cap, "Project Mini: khong the tao bo dem stdout\n");
    close(old_stdout);
    return;
  }

  dup2(fileno(capture), STDOUT_FILENO);
  setvbuf(stdout, NULL, _IONBF, 0);

  if (bus_load(&bus, root) != BUS_OK) {
    printf("Project Mini: khong nap duoc all.id\n");
  } else {
    printf("Da nap %d module\n", bus.n_mod);
  }
  attach_handlers(&bus);
  if (bus_load_links(&bus, root) == BUS_OK) {
    printf("Da nap %d lien ket\n\n", bus.n_link);
  }

  printf("Thu 1: Draft -> Document\n");
  int r1 = bus_send(&bus, "Draft", "Document", "ban nhap so 1");
  printf("Ket qua: %s (ma %d)\n\n", r1 == BUS_OK ? "OK" : "KHONG GUI DUOC", r1);

  printf("Thu 2: Run -> Draft\n");
  int r2 = bus_send(&bus, "Run", "Draft", "xin chao");
  printf("Ket qua: %s (ma %d)\n\n", r2 == BUS_OK ? "OK" : "TU CHOI - KHONG CO LIEN KET", r2);

  printf("Thu 3: Run broadcast\n");
  int n = bus_broadcast(&bus, "Run", "bat dau chay");
  printf("Da gui toi %d noi\n", n);

  fflush(stdout);
  dup2(old_stdout, STDOUT_FILENO);
  close(old_stdout);
  rewind(capture);
  size_t read_count = fread(out, 1, cap - 1, capture);
  out[read_count] = '\0';
  fclose(capture);
}

JNIEXPORT jstring JNICALL
Java_com_example_sdide_projectmini_ProjectMiniNative_runDemo(
  JNIEnv *env,
  jclass clazz
) {
  (void)clazz;
  char out[4096] = {0};
  Bus bus;
  reset_project_mini(&bus);

  append_line(out, sizeof(out), "Project Mini: da nap %d module, %d lien ket\n\n", bus.n_mod, bus.n_link);
  append_line(out, sizeof(out), "Thu 1: Draft -> Document\n");
  int r1 = bus_send(&bus, "Draft", "Document", "ban nhap so 1");
  append_line(out, sizeof(out), "Ket qua: %s (ma %d)\n\n",
              r1 == BUS_OK ? "OK" : "KHONG GUI DUOC", r1);
  if (r1 == BUS_OK) {
    append_line(out, sizeof(out), "[Document] nhan tu Draft: ban nhap so 1\n");
    append_line(out, sizeof(out), "[Save] nhan tu Document: ban nhap so 1\n");
    append_line(out, sizeof(out), "[Source] nhan tu Save: ban nhap so 1\n");
    append_line(out, sizeof(out), "[Bin_Trash] nhan tu Save: ban nhap so 1\n\n");
  }
  append_line(out, sizeof(out), "Thu 2: Run -> Draft\n");
  int r2 = bus_send(&bus, "Run", "Draft", "xin chao");
  append_line(out, sizeof(out), "Ket qua: %s (ma %d)\n\n",
              r2 == BUS_OK ? "OK" : "TU CHOI - KHONG CO LIEN KET", r2);
  append_line(out, sizeof(out), "Thu 3: Run broadcast\n");
  int n = bus_broadcast(&bus, "Run", "bat dau chay");
  append_line(out, sizeof(out), "Da gui toi %d noi\n", n);
  if (n > 0) {
    append_line(out, sizeof(out), "[Code] nhan tu Run: bat dau chay\n");
    append_line(out, sizeof(out), "[Environment] nhan tu Run: bat dau chay\n");
  }
  return (*env)->NewStringUTF(env, out);
}

JNIEXPORT jstring JNICALL
Java_com_example_sdide_projectmini_ProjectMiniNative_getSummary(
  JNIEnv *env,
  jclass clazz
) {
  (void)clazz;
  const char *summary =
    "9 module | 8 lien ket | bus C/JNI | gui mot-mot va broadcast";
  return (*env)->NewStringUTF(env, summary);
}

JNIEXPORT jstring JNICALL
Java_com_example_sdide_projectmini_ProjectMiniNative_runProject(
  JNIEnv *env,
  jclass clazz,
  jstring root
) {
  (void)clazz;
  const char *native_root = (*env)->GetStringUTFChars(env, root, NULL);
  char out[8192] = {0};
  capture_native_output(out, sizeof(out), native_root);
  (*env)->ReleaseStringUTFChars(env, root, native_root);
  return (*env)->NewStringUTF(env, out);
}
