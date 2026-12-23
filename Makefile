# Association Rules Lab - plain javac build, no external dependencies.
# Requires JDK 21. Override with: make JAVA_HOME=/path/to/jdk-21 test
ifdef JAVA_HOME
JAVAC := $(JAVA_HOME)/bin/javac
JAVA  := $(JAVA_HOME)/bin/java
else
JAVAC := javac
JAVA  := java
endif

MAIN_SOURCES := $(shell find src -name '*.java')
TEST_SOURCES := $(shell find tests -name '*.java')

.PHONY: build test demo classic clean

build:
	mkdir -p out
	$(JAVAC) -d out $(MAIN_SOURCES)

test: build
	$(JAVAC) -cp out -d out $(TEST_SOURCES)
	$(JAVA) -cp out lab.association.AssociationRulesTest

demo: build
	$(JAVA) -cp out lab.association.Main

classic: build
	$(JAVA) -cp out lab.association.Main --classic --minsup 0.6 --minconf 0.7

clean:
	rm -rf out
