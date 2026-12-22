#!/bin/bash
set -e
mkdir -p ~/backups
docker compose -f docker-compose.prod.yml exec -T postgres pg_dump -U postgres copilot > ~/backups/copilot-$(date +%F).sql
ls -lh ~/backups