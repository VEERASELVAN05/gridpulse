FROM python:3.12-slim
WORKDIR /app
RUN useradd -r -u 1001 app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY . .
USER app
CMD ["python", "main.py"]