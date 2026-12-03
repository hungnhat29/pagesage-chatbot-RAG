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
dump:
	mkdir -p backups && $(COMPOSE) exec -T postgres pg_dump -U app app | gzip > backups/$$(date +%F).sql.gz
eval-align:
	./scripts/eval.sh align
eval-discrepancy:
	./scripts/eval.sh discrepancy
eval-qa:
	./scripts/eval.sh qa
design-tokens: ## sinh token Tailwind v4 từ DESIGN.md
	npx @google/design.md lint design/DESIGN.md && npx @google/design.md export --format css-tailwind design/DESIGN.md > frontend/app/styles/tokens.css
.PHONY: up down test lint e2e e2e-live deploy seed dump eval-align eval-discrepancy eval-qa design-tokens
