JAVAC      ?= javac
JAVA       ?= java
JAR        ?= jar
JFLAGS     ?= -g -Xlint:all

SRC_DIR    := src
BUILD_DIR  := bin
MAIN_CLASS ?= bd.Main1
JAR_FILE   := mini-sgbd.jar

SOURCES    := $(shell find $(SRC_DIR) -name '*.java')
STAMP      := $(BUILD_DIR)/.compiled

.PHONY: all build run jar clean

all: build

build: $(STAMP)

# Recompile everything whenever any source changes (avoids stale cross-class dependencies)
$(STAMP): $(SOURCES)
	@mkdir -p $(BUILD_DIR)
	$(JAVAC) $(JFLAGS) -d $(BUILD_DIR) $(SOURCES)
	@touch $@

run: build
	$(JAVA) -cp $(BUILD_DIR) $(MAIN_CLASS)

jar: build
	$(JAR) --create --file $(JAR_FILE) --main-class $(MAIN_CLASS) -C $(BUILD_DIR) .

clean:
	rm -rf $(BUILD_DIR) $(JAR_FILE)
