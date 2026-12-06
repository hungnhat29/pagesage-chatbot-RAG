# Lệnh dự án. Trên Windows chạy trong Git Bash, và mở terminal ở đường dẫn ổ đĩa CHỮ HOA (D:\...)
# — Vitest nạp trùng module nếu cwd là "d:\" (xem .dev-memory/LESSONS.md L-003).
COMPOSE=docker compose
up:            ## chạy toàn bộ ở máy dev (cần .env, chép từ .env.example)
	$(COMPOSE) up -d --build
down:
	$(COMPOSE) down
test:          ## unit + contract (backend cần Docker cho Testcontainers)
	cd backend && ./mvnw -q -B test
	cd frontend && npm test -- --run
lint:
	cd frontend && npm run lint && npm run typecheck
e2e:           ## Playwright với API giả lập
	cd frontend && npx playwright test --project=mock
e2e-live:      ## Playwright trên bản deploy: make e2e-live BASE_URL=http://<máy-demo>:3000
	cd frontend && BASE_URL=$(BASE_URL) npx playwright test --project=live
deploy:        ## chạy trên máy demo
	git pull && $(COMPOSE) up -d --build
seed:          ## tạo môn demo: make seed SEED_PDF=/đường/dẫn/goodrich.pdf
	SEED_PDF=$(SEED_PDF) ./scripts/seed.sh
dump:          ## sao lưu DB → backups/<ngày>.sql.gz (không commit). Windows: dump.bat
	mkdir -p backups && $(COMPOSE) exec -T postgres pg_dump -U app app | gzip > backups/$$(date +%F).sql.gz
restore:       ## make restore DUMP=backups/2026-12-06.sql.gz — XÓA dữ liệu hiện có. Windows: restore.bat -Dump …
	test -f "$(DUMP)"
	$(COMPOSE) stop backend
	$(COMPOSE) exec -T postgres psql -q -U app -d postgres -c 'DROP DATABASE IF EXISTS app WITH (FORCE)' -c 'CREATE DATABASE app OWNER app'
	gunzip -c "$(DUMP)" | $(COMPOSE) exec -T postgres psql -q -U app -d app -v ON_ERROR_STOP=1 > /dev/null
	$(COMPOSE) start backend
# US-17: make eval-align COURSE=<id môn có giáo trình CHÍNH> [BASE_URL=http://localhost:8080]
BASE_URL ?= http://localhost:8080
eval-align:
	python -m unittest eval/scripts/test_eval_align.py
	python -I eval/scripts/eval_align.py --base $(BASE_URL) --course $(COURSE) --zip docs/demo/1_CSD201.zip
# US-18: make eval-discrepancy COURSE=<id> [SPLIT=dev|test]
SPLIT ?= dev
eval-discrepancy:
	python -m unittest eval/scripts/test_eval_discrepancy.py
	python -I eval/scripts/eval_discrepancy.py --base $(BASE_URL) --course $(COURSE) --split $(SPLIT)
# US-19: make eval-qa COURSE=<id>; chấm xong: python -I eval/scripts/eval_qa.py --score <grading.csv>; dựng trang Kết quả: make results
eval-qa:
	python -m unittest eval/scripts/test_eval_qa.py
	python -I eval/scripts/eval_qa.py --base $(BASE_URL) --course $(COURSE)
results:
	python -m unittest eval/scripts/test_build_results.py
	python -I eval/scripts/build_results.py
design-tokens: ## sinh token Tailwind v4 từ DESIGN.md
	npx @google/design.md lint design/DESIGN.md && npx @google/design.md export --format css-tailwind design/DESIGN.md > frontend/app/styles/tokens.css
.PHONY: results up down test lint e2e e2e-live deploy seed dump restore eval-align eval-discrepancy eval-qa design-tokens
