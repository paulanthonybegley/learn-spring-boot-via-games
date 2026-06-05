.PHONY: build run clean help

help:
	@echo "Available commands for spring-pong-hello:"
	@echo "  make build  - Build this submodule"
	@echo "  make run    - Run this hello game simulation"
	@echo "  make clean  - Clean build artifacts"

build:
	cd .. && ./gradlew :spring-pong-hello:build -x test

run:
	cd .. && ./gradlew :spring-pong-hello:bootRun

clean:
	cd .. && ./gradlew :spring-pong-hello:clean
