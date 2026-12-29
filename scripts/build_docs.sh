#!/bin/bash
# 把 docs/ 下的四份正式 Markdown 文档导出为 Word（需要 pandoc 与 python-docx），并调整为规范中文排版。
# 用法：bash scripts/build_docs.sh
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PYTHON_DOCX="python3"
if ! python3 -c "import docx" 2>/dev/null; then
  if [ -x "/opt/anaconda3/bin/python" ] && /opt/anaconda3/bin/python -c "import docx" 2>/dev/null; then
    PYTHON_DOCX="/opt/anaconda3/bin/python"
  fi
fi
cd "$ROOT/docs"
mkdir -p word
for name in 软件需求规约 软件设计模型 测试报告 人机协作开发经验报告; do
  pandoc "$name.md" -o "word/思源Space_${name}.docx" \
    --from markdown+east_asian_line_breaks \
    --toc --toc-depth=2 -M toc-title=目录 \
    --lua-filter "$ROOT/scripts/image_width.lua"
  "$PYTHON_DOCX" "$ROOT/scripts/polish_docx.py" "word/思源Space_${name}.docx"
  echo "已导出 docs/word/思源Space_${name}.docx"
done
