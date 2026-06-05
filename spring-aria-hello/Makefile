.PHONY: build run clean help

help:
	@echo "Available commands for spring-aria-hello:"
	@echo "  make build  - Build this submodule"
	@echo "  make run    - Run this hello game simulation"
	@echo "  make clean  - Clean build artifacts"

build:
	cd .. && ./gradlew :spring-aria-hello:build -x test

run:
	cd .. && ./gradlew :spring-aria-hello:bootRun

clean:
	cd .. && ./gradlew :spring-aria-hello:clean
