.PHONY: build run-pong run-snake run-shooter run-aria run-souls run-survivors clean help

help:
	@echo "Spring Gaming Semantics Tutorial Orchestration:"
	@echo "  make build         - Build all hello game variants"
	@echo "  make run-pong      - Run Pong hello simulation (Dynamic Bean Registration)"
	@echo "  make run-snake     - Run Snake hello simulation (Scheduled loop)"
	@echo "  make run-shooter   - Run Shooter hello simulation (Dynamic Bean Destruction)"
	@echo "  make run-aria      - Run Aria hello simulation (Dependency graph visualization)"
	@echo "  make run-souls     - Run Souls hello simulation (Method security PreAuthorize)"
	@echo "  make run-survivors - Run Survivors hello simulation (Transactions rollback & Update lifecycle)"
	@echo "  make clean         - Clean all projects"

build:
	./gradlew build -x test

run-pong:
	./gradlew :spring-pong-hello:bootRun

run-snake:
	./gradlew :spring-snake-hello:bootRun

run-shooter:
	./gradlew :spring-shooter-hello:bootRun

run-aria:
	./gradlew :spring-aria-hello:bootRun

run-souls:
	./gradlew :spring-souls-hello:bootRun

run-survivors:
	./gradlew :spring-survivors-hello:bootRun

clean:
	./gradlew clean
