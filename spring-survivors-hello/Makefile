.PHONY: build run clean help

help:
	@echo "Available commands for spring-survivors-hello:"
	@echo "  make build  - Build this submodule"
	@echo "  make run    - Run this hello game simulation"
	@echo "  make clean  - Clean build artifacts"

build:
	cd .. && ./gradlew :spring-survivors-hello:build -x test

run:
	cd .. && ./gradlew :spring-survivors-hello:bootRun

clean:
	cd .. && ./gradlew :spring-survivors-hello:clean
