## Category AI (offline, lightweight)

### Mục tiêu
- Gợi ý category từ mô tả giao dịch tiếng Việt (có dấu/không dấu)
- Hybrid: rule-based + ML nhỏ (TF-IDF + Logistic Regression)
- Export model JSON để dùng trực tiếp trong Android (không cần TFLite)

### Chạy train/evaluate + export model

```bash
python -m venv .venv
source .venv/Scripts/activate  # Windows Git Bash
pip install -r requirements.txt
python train_export.py
```

Output: `tools/category_ai/out/category_model_v1.json`

### Tích hợp Android
- Copy file JSON sang `app/src/main/assets/ai/category_model_v1.json`
- App sẽ load model và chạy inference offline.

