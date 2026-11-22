CC     = gcc
CFLAGS = -Wall -Wextra -g -I Main/Code_main

SRCS = Main/Code_main/main.c Main/Code_main/bus.c \
       Bin_Trash/Bin_Trash.c Connection/Connection.c Document/Document.c \
       Draft/Draft.c Source/Source.c Code/Code.c \
       Environment/Environment.c Run/Run.c Save/Save.c

mini: $(SRCS)
	$(CC) $(CFLAGS) -o mini $(SRCS)

test: mini
	./mini .

clean:
	rm -f mini
