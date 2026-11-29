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
COPY agent.py voices.py lesson_flow.py roleplay_flow.py onboarding_flow.py token_server.py bilingual.py avatar_session.py backend_client.py writing_grader.py ./

# Create non-root user for security
RUN useradd -m -u 1000 appuser && chown -R appuser:appuser /app
USER appuser

ENV PYTHONUNBUFFERED=1

CMD ["python", "agent.py", "start"]
