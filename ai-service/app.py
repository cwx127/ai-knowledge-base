from flask import Flask, request, jsonify
import os
import requests
from dotenv import load_dotenv

load_dotenv()

app = Flask(__name__)

# 智谱 AI API 配置
ZHIYUAN_API_KEY = os.getenv('ZHIYUAN_API_KEY', '')
BASE_URL = "https://open.bigmodel.cn/api/paas/v4"

@app.route('/embed', methods=['POST'])
def embed():
    """文本转向量（使用智谱 Embedding API）"""
    try:
        data = request.get_json()
        text = data.get('text', '')

        if not text:
            return jsonify({"error": "text is required"}), 400

        headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {ZHIYUAN_API_KEY}"
        }

        payload = {
            "model": "embedding-2",
            "input": text
        }

        response = requests.post(f"{BASE_URL}/embeddings", headers=headers, json=payload)
        response.raise_for_status()

        result = response.json()
        vector = result['data'][0]['embedding']

        return jsonify({"vector": vector})

    except Exception as e:
        app.logger.error(f"Embedding API error: {str(e)}")
        mock_vector = [0.0] * 1024  # 智谱 embedding-2 是 1024 维
        return jsonify({"vector": mock_vector})

@app.route('/chat', methods=['POST'])
def chat():
    """LLM 对话（使用智谱 Chat API）"""
    try:
        data = request.get_json()
        prompt = data.get('prompt', '')
        max_tokens = data.get('max_tokens', 2000)
        temperature = data.get('temperature', 0.7)

        if not prompt:
            return jsonify({"error": "prompt is required"}), 400

        headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {ZHIYUAN_API_KEY}"
        }

        payload = {
            "model": "glm-4",
            "messages": [
                {
                    "role": "system",
                    "content": "你是一个智能助手，擅长基于提供的知识文档回答问题。"
                },
                {
                    "role": "user",
                    "content": prompt
                }
            ],
            "max_tokens": max_tokens,
            "temperature": temperature
        }

        response = requests.post(f"{BASE_URL}/chat/completions", headers=headers, json=payload)
        response.raise_for_status()

        result = response.json()
        answer = result['choices'][0]['message']['content']

        return jsonify({"response": answer})

    except Exception as e:
        app.logger.error(f"Chat API error: {str(e)}")
        return jsonify({
            "response": "抱歉，AI 服务暂时不可用。这是一个模拟回答。"
        })

@app.route('/health', methods=['GET'])
def health():
    return jsonify({"status": "ok"})

if __name__ == '__main__':
    port = int(os.getenv('PORT', 5001))
    app.run(host='0.0.0.0', port=port, debug=True)