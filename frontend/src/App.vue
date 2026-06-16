<template>
  <div class="chat-app">
    <aside class="sidebar">
      <div class="logo">AI 知识库</div>
      
      <button @click="createSession" class="new-btn">+ 新建会话</button>
      
      <div class="sessions">
        <div 
          v-for="session in sessions" 
          :key="session.id"
          :class="['session-item', { active: currentSessionId === session.id }]"
          @click="selectSession(session.id)"
        >
          {{ session.title }}
        </div>
      </div>
      
      <div class="docs-section">
        <div class="section-title">文档管理</div>
        <button @click="showUpload = true" class="upload-btn">上传文档</button>
        <div v-if="documents.length > 0" class="doc-list">
          <div v-for="doc in documents" :key="doc.id" class="doc-item">
            <span class="doc-name">📄 {{ doc.filename }}</span>
            <button @click="deleteDocument(doc.id)" class="delete-btn">×</button>
          </div>
        </div>
      </div>
    </aside>
    
    <main class="chat-area">
      <div class="messages" ref="messageContainer">
        <div v-if="messages.length === 0" class="empty-state">
          <div class="empty-icon">🤖</div>
          <p>开始对话吧！</p>
          <p class="hint">上传文档后，AI会基于文档内容回答你的问题</p>
        </div>
        
        <div v-for="msg in messages" :key="msg.id" :class="['message', msg.role]">
          <div class="avatar">{{ msg.role === 'user' ? '我' : 'AI' }}</div>
          <div class="content">
            <p>{{ msg.content }}</p>
            
            <div v-if="msg.sources?.length" class="sources">
              <div class="sources-title">参考来源</div>
              <div v-for="(source, idx) in msg.sources" :key="idx" class="source">
                <span class="source-name">{{ source.docName }}</span>
                <p>{{ source.content }}</p>
              </div>
            </div>
          </div>
        </div>
      </div>
      
      <div class="input-area">
        <input 
          v-model="inputText"
          @keyup.enter="sendMessage"
          placeholder="输入问题..."
          class="input"
        />
        <button @click="sendMessage" class="send-btn">发送</button>
      </div>
    </main>
    
    <div v-if="showUpload" class="modal" @click.self="showUpload = false">
      <div class="modal-content">
        <div class="modal-header">上传文档</div>
        <input type="file" @change="handleFile" ref="fileInput" class="file-input" />
        <button @click="submitUpload" class="upload-submit">确认上传</button>
        <button @click="showUpload = false" class="modal-close">取消</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import axios from 'axios'

axios.defaults.baseURL = 'http://localhost:8080'

const sessions = ref([])
const currentSessionId = ref(null)
const messages = ref([])
const inputText = ref('')
const documents = ref([])
const showUpload = ref(false)
const fileInput = ref(null)
const messageContainer = ref(null)
const selectedFile = ref(null)

const createSession = async () => {
  const res = await axios.post('/api/chat/session')
  sessions.value.unshift(res.data.data)
  selectSession(res.data.data.id)
}

const selectSession = async (sessionId) => {
  currentSessionId.value = sessionId
  const res = await axios.get(`/api/chat/messages/${sessionId}`)
  messages.value = res.data.data
  scrollToBottom()
}

const sendMessage = async () => {
  if (!inputText.value.trim() || !currentSessionId.value) return
  
  const res = await axios.post('/api/chat/message', {
    sessionId: currentSessionId.value,
    question: inputText.value
  })
  
  messages.value.push(res.data.data)
  inputText.value = ''
  scrollToBottom()
}

const scrollToBottom = () => {
  nextTick(() => {
    if (messageContainer.value) {
      messageContainer.value.scrollTop = messageContainer.value.scrollHeight
    }
  })
}

const handleFile = (e) => {
  selectedFile.value = e.target.files[0]
}

const submitUpload = async () => {
  if (!selectedFile.value) return
  
  const formData = new FormData()
  formData.append('file', selectedFile.value)
  
  await axios.post('/api/documents/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
  
  showUpload.value = false
  selectedFile.value = null
  fileInput.value.value = ''
  loadDocuments()
}

const loadSessions = async () => {
  const res = await axios.get('/api/chat/sessions')
  sessions.value = res.data.data
  if (sessions.value.length > 0) {
    selectSession(sessions.value[0].id)
  }
}

const loadDocuments = async () => {
  const res = await axios.get('/api/documents')
  documents.value = res.data.data
}

const deleteDocument = async (docId) => {
  if (confirm('确定要删除这个文档吗？')) {
    await axios.delete(`/api/documents/${docId}`)
    loadDocuments()
  }
}

onMounted(() => {
  loadSessions()
  loadDocuments()
})
</script>

<style scoped>
.chat-app {
  display: flex;
  height: 100vh;
  background: #f5f5f5;
}

.sidebar {
  width: 260px;
  background: #2d3748;
  color: white;
  padding: 20px;
  display: flex;
  flex-direction: column;
}

.logo {
  font-size: 18px;
  font-weight: bold;
  margin-bottom: 20px;
}

.new-btn {
  width: 100%;
  padding: 12px;
  border: 1px dashed #4a5568;
  border-radius: 8px;
  background: transparent;
  color: white;
  cursor: pointer;
  margin-bottom: 20px;
}

.new-btn:hover {
  background: rgba(255, 255, 255, 0.1);
}

.sessions {
  flex: 1;
  overflow-y: auto;
}

.session-item {
  padding: 10px 12px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 5px;
}

.session-item:hover {
  background: rgba(255, 255, 255, 0.1);
}

.session-item.active {
  background: #4299e1;
}

.docs-section {
  margin-top: 20px;
  padding-top: 20px;
  border-top: 1px solid #4a5568;
}

.section-title {
  font-size: 12px;
  color: #a0aec0;
  margin-bottom: 10px;
}

.upload-btn {
  width: 100%;
  padding: 8px;
  border: none;
  border-radius: 6px;
  background: #4299e1;
  color: white;
  cursor: pointer;
  margin-bottom: 10px;
}

.doc-list {
  max-height: 150px;
  overflow-y: auto;
}

.doc-item {
  padding: 8px;
  font-size: 13px;
  color: #a0aec0;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.doc-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.delete-btn {
  background: transparent;
  border: none;
  color: #e53e3e;
  font-size: 18px;
  cursor: pointer;
  padding: 0 4px;
  opacity: 0;
  transition: opacity 0.2s;
}

.doc-item:hover .delete-btn {
  opacity: 1;
}

.chat-area {
  flex: 1;
  display: flex;
  flex-direction: column;
  background: white;
}

.messages {
  flex: 1;
  overflow-y: auto;
  padding: 20px;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 60%;
  color: #999;
}

.empty-icon {
  font-size: 60px;
  margin-bottom: 20px;
}

.empty-state p {
  margin: 5px 0;
}

.hint {
  font-size: 14px;
  color: #ccc;
}

.message {
  display: flex;
  margin-bottom: 15px;
}

.message.user {
  justify-content: flex-end;
}

.message.user .content {
  background: #4299e1;
  color: white;
}

.message.assistant .content {
  background: #f1f1f1;
}

.avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: #e2e8f0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  margin-right: 10px;
  flex-shrink: 0;
}

.message.user .avatar {
  margin-right: 0;
  margin-left: 10px;
}

.content {
  max-width: 60%;
  padding: 12px 16px;
  border-radius: 16px;
  line-height: 1.5;
}

.user .content {
  border-bottom-right-radius: 4px;
}

.assistant .content {
  border-bottom-left-radius: 4px;
}

.sources {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid rgba(0,0,0,0.1);
}

.sources-title {
  font-size: 12px;
  color: #666;
  margin-bottom: 8px;
}

.source {
  padding: 8px;
  background: rgba(0,0,0,0.05);
  border-radius: 6px;
  margin-bottom: 5px;
}

.source-name {
  font-size: 12px;
  color: #4299e1;
}

.source p {
  font-size: 13px;
  color: #666;
  margin: 5px 0 0 0;
}

.input-area {
  padding: 15px 20px;
  border-top: 1px solid #e2e8f0;
  display: flex;
  gap: 10px;
}

.input {
  flex: 1;
  padding: 12px 16px;
  border: 1px solid #e2e8f0;
  border-radius: 24px;
  outline: none;
  font-size: 14px;
}

.input:focus {
  border-color: #4299e1;
}

.send-btn {
  padding: 12px 24px;
  background: #4299e1;
  color: white;
  border: none;
  border-radius: 24px;
  cursor: pointer;
}

.send-btn:hover {
  background: #3182ce;
}

.modal {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0,0,0,0.5);
  display: flex;
  align-items: center;
  justify-content: center;
}

.modal-content {
  background: white;
  padding: 20px;
  border-radius: 8px;
  width: 300px;
}

.modal-header {
  font-weight: bold;
  margin-bottom: 15px;
}

.file-input {
  margin-bottom: 15px;
}

.upload-submit {
  width: 100%;
  padding: 10px;
  background: #4299e1;
  color: white;
  border: none;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 10px;
}

.modal-close {
  width: 100%;
  padding: 10px;
  background: #e2e8f0;
  border: none;
  border-radius: 6px;
  cursor: pointer;
}
</style>