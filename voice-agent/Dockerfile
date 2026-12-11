FROM python:3.11-slim

# Install system dependencies for audio decoding, webrtc, and native extensions
RUN apt-get update && apt-get install -y --no-install-recommends \
    build-essential \
    gcc \
    ffmpeg \
    libasound2-dev \
    curl \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

# Install Python dependencies
COPY requirements.txt ./
RUN pip install --no-cache-dir --upgrade pip && \
    pip install --no-cache-dir -r requirements.txt

# Copy agent sources
COPY agent.py voices.py lesson_flow.py roleplay_flow.py onboarding_flow.py token_server.py bilingual.py avatar_session.py backend_client.py writing_grader.py audio_hygiene.py ./

# Create non-root user and pre-create HuggingFace cache directory owned by appuser
RUN useradd -m -u 1000 appuser && \
    mkdir -p /app/.cache/huggingface && \
    chown -R appuser:appuser /app
USER appuser

ENV PYTHONUNBUFFERED=1
ENV HF_HOME=/app/.cache/huggingface

# Bake Silero VAD & Multilingual Turn Detector ONNX weights into the image
RUN python agent.py download-files

CMD ["python", "agent.py", "start"]
