import express from 'express'
import cors from 'cors'
import dotenv from 'dotenv'
import multer from 'multer'
import AWS from 'aws-sdk'
import fs from 'fs'
import axios from 'axios'
import FormData from 'form-data'
import { connectDB, getDB } from './db/mongo.js'

// ====== NEW: Gemini ======
import { GoogleGenerativeAI } from '@google/generative-ai'

dotenv.config()
const app = express()
const PORT = 3001

app.use(cors())
app.use(express.json())

const upload = multer({ dest: 'uploads/' })

// ====== AWS S3 ======
AWS.config.update({
  accessKeyId: process.env.AWS_ACCESS_KEY_ID,
  secretAccessKey: process.env.AWS_SECRET_ACCESS_KEY,
  region: process.env.AWS_REGION,
})
const s3 = new AWS.S3()

// ====== APIs keys ======
const ELEVENLABS_API_KEY = process.env.ELEVENLABS_API_KEY

// ====== NEW: Gemini client (dùng GEMINI_API_KEY hoặc GOOGLE_API_KEY) ======
const GEMINI_KEY = process.env.GEMINI_API_KEY || process.env.GOOGLE_API_KEY
const genAI = GEMINI_KEY ? new GoogleGenerativeAI(GEMINI_KEY) : null

// ====== NEW: cấu hình output dạng JSON chuẩn ======
const generationConfig = {
  responseMimeType: 'application/json',
  responseSchema: {
    type: 'object',
    properties: {
      summary: { type: 'string' },
      keyPoints: { type: 'array', items: { type: 'string' } },
      actionItems: { type: 'array', items: { type: 'string' } },
      suggestions: { type: 'array', items: { type: 'string' } },
      sentiment: { type: 'string', enum: ['positive', 'neutral', 'negative'] }
    },
    required: ['summary', 'keyPoints', 'actionItems', 'suggestions', 'sentiment']
  }
}

function buildTextPrompt(transcript) {
  return `
Bạn là trợ lý tóm tắt cuộc phỏng vấn/cuộc họp bằng TIẾNG VIỆT.
YÊU CẦU:
- Summary: 5–10 câu, súc tích.
- KeyPoints: 5–8 gạch đầu dòng (ý chính).
- ActionItems: 3–6 việc cần làm (bắt đầu bằng động từ).
- Suggestions: 3–6 gợi ý cải thiện, thực tế.
- Sentiment: "positive" | "neutral" | "negative".

TRANSCRIPT:
${transcript}
`
}

const modelName = 'gemini-1.5-flash'

// Helper: parse JSON an toàn
function parseJSONSafe(text) {
  try { return JSON.parse(text) } catch { return null }
}

// Helper: tải audio từ URL (S3) thành base64 để Gemini “nghe”
async function audioToBase64(url) {
  const r = await fetch(url)
  if (!r.ok) throw new Error(`Fetch audio failed: ${r.status}`)
  const ab = await r.arrayBuffer()
  return Buffer.from(ab).toString('base64')
}

// ====== NEW: hàm gọi Gemini tóm tắt từ transcript hoặc audio ======
async function summarizeWithGemini({ transcript, s3_url, mimeType = 'audio/m4a' }) {
  if (!genAI) throw new Error('GEMINI_API_KEY/GOOGLE_API_KEY is missing')

  const model = genAI.getGenerativeModel({ model: modelName, generationConfig })

  let contents = []
  if (transcript && transcript.trim()) {
    // Luôn sử dụng cú pháp đầy đủ, ngay cả khi chỉ có text
    contents.push({ role: 'user', parts: [{ text: buildTextPrompt(transcript) }] })
  } else {
    // Không có transcript -> cho Gemini nghe audio
    if (!s3_url) throw new Error('Need transcript or s3_url for summarization')
    const base64 = await audioToBase64(s3_url)
    contents.push({
      role: 'user',
      parts: [
        { text: buildTextPrompt('Transcript not provided; infer from audio.') },
        { inlineData: { mimeType, data: base64 } }
      ]
    })
  }

  // Gửi request với cú pháp thống nhất
  const result = await model.generateContent({ contents })

  // Gemini trả về text JSON (vì đã set responseMimeType)
  const parsed = parseJSONSafe(result.response.text())
  if (!parsed) {
    // Fallback: nếu không parse được, trả về khung tối thiểu
    return {
      summary: result.response.text(),
      keyPoints: [],
      actionItems: [],
      suggestions: [],
      sentiment: 'neutral'
    }
  }
  return parsed
}

/**
 * API: Upload Audio -> S3 -> STT (ElevenLabs) -> Lưu transcript vào MongoDB
 *       -> NEW: Gọi Gemini để tóm tắt và lưu luôn (summary/key_points/...)
 */
app.post('/upload-audio', upload.single('audio'), async (req, res) => {
  console.log('📥 Nhận yêu cầu upload...')

  const file = req.file
  const email = req.body.email

  if (!file || !email) {
    console.error('❌ Thiếu file hoặc email:', { file, email })
    return res
      .status(400)
      .json({ success: false, message: 'Missing file or email' })
  }

  console.log('🎵 File:', file.originalname)
  console.log('📩 Email:', email)

  const tempFilePath = file.path

  try {
    // 1) Upload S3
    const fileStream = fs.createReadStream(tempFilePath)
    const key = `audio/${Date.now()}_${file.originalname}`
    const uploadParams = {
      Bucket: process.env.AWS_BUCKET_NAME,
      Key: key,
      Body: fileStream,
      ContentType: file.mimetype,
    }
    console.log('⬆️ Uploading to S3...')
    const s3Result = await s3.upload(uploadParams).promise()
    const s3Url = s3Result.Location
    console.log('✅ Uploaded to S3:', s3Url)

    // 2) STT ElevenLabs (dùng S3 public URL)
    const form = new FormData()
    form.append('cloud_storage_url', s3Url)
    form.append('model_id', 'scribe_v1')
    form.append('language', 'vi')

    console.log('🧠 Requesting STT from ElevenLabs with S3 public URL...')
    const sttResponse = await axios.post(
      'https://api.elevenlabs.io/v1/speech-to-text',
      form,
      {
        headers: {
          ...form.getHeaders(),
          'xi-api-key': ELEVENLABS_API_KEY,
        },
        maxBodyLength: Infinity,
        maxContentLength: Infinity,
      }
    )
    const transcript = sttResponse.data?.text || 'No transcript available'
    console.log('📝 Transcript length:', transcript.length)

    // 3) Gọi Gemini tóm tắt dựa trên transcript
    console.log('✨ Requesting AI summary from Gemini...')
    const ai = await summarizeWithGemini({ transcript })
    console.log('✅ Gemini summarized successfully.')

    // 4) Lưu vào MongoDB
    const db = getDB()
    const doc = {
      email,
      file_name: file.originalname,
      s3_url: s3Url,
      uploaded_at: new Date(),
      transcript,
      summary: ai.summary,
      key_points: ai.keyPoints,
      action_items: ai.actionItems,
      suggestions: ai.suggestions,
      sentiment: ai.sentiment,
      summarized_at: new Date()
    }

    await db.collection('recordings').insertOne(doc)

    res.json({
      success: true,
      url: s3Url,
      transcript,
      ai_summary: {
        summary: doc.summary,
        key_points: doc.key_points,
        action_items: doc.action_items,
        suggestions: doc.suggestions,
        sentiment: doc.sentiment
      }
    })
  } catch (err) {
    // Xử lý và log lỗi chi tiết
    console.error('❌ Error during upload/STT/summarization:', err.message)
    res.status(500).json({
      success: false,
      message: 'An error occurred during processing.',
      error: err.message,
      details: err.response?.data || null // Thêm chi tiết lỗi từ API
    })
  } finally {
    // Đảm bảo file tạm luôn bị xóa
    if (file && fs.existsSync(tempFilePath)) {
      fs.unlinkSync(tempFilePath)
      console.log('🧹 Đã xóa file tạm:', tempFilePath)
    }
  }
})


/**
 * API: Get all questions
 */
app.get('/api/questions', async (req, res) => {
  try {
    const db = getDB()
    const questions = await db.collection('questions').find().toArray()
    res.json(questions)
  } catch (err) {
    console.error('❌ Failed to fetch questions:', err)
    res.status(500).json({ message: 'Internal server error' })
  }
})

/**
 * API: Lấy danh sách bản ghi âm theo email
 */
app.get('/api/recordings', async (req, res) => {
  const { email } = req.query
  const db = getDB()
  const recordings = await db
    .collection('recordings')
    .find({ email })
    .sort({ uploaded_at: -1 })
    .toArray()
  res.json(recordings)
})

/**
 * API: Đăng nhập
 */
app.post('/api/login', async (req, res) => {
  const { email, password } = req.body
  const db = getDB()
  const user = await db.collection('users').findOne({ email, password })
  if (user) {
    res.json({ success: true, message: 'Login successful' })
  } else {
    res.status(401).json({
      success: false,
      message: 'Incorrect email or password. Please try again.',
    })
  }
})

/**
 * API: Đăng xuất (giả lập)
 */
app.post('/api/signout', (req, res) => {
  res.json({ success: true, message: 'User signed out successfully' })
})

/**
 * ===== NEW: API tóm tắt on demand =====
 * POST /ai/summarize
 * Body có thể là:
 *  - { email, file_name }  -> lấy transcript/s3_url từ DB để tóm tắt lại
 *  - { transcript }        -> tóm tắt trực tiếp
 *  - { s3_url, mimeType? } -> cho Gemini nghe file
 */
app.post('/ai/summarize', async (req, res) => {
  try {
    const { email, file_name, transcript, s3_url, mimeType = 'audio/m4a' } = req.body

    let payload = { transcript, s3_url, mimeType }

    if (!transcript && !s3_url && email && file_name) {
      const db = getDB()
      const rec = await db.collection('recordings').findOne({ email, file_name })
      if (!rec) return res.status(404).json({ error: 'Recording not found' })
      payload = { transcript: rec.transcript, s3_url: rec.s3_url, mimeType }
    }

    const ai = await summarizeWithGemini(payload)

    // Lưu/merge vào bản ghi nếu có email + file_name
    if (email && file_name) {
      const db = getDB()
      await db.collection('recordings').updateOne(
        { email, file_name },
        {
          $set: {
            summary: ai.summary,
            key_points: ai.keyPoints,
            action_items: ai.actionItems,
            suggestions: ai.suggestions,
            sentiment: ai.sentiment,
            summarized_at: new Date()
          }
        },
        { upsert: true }
      )
    }

    res.json(ai)
  } catch (err) {
    console.error('❌ summarize error:', err)
    res.status(500).json({ error: err.message })
  }
})

/**
 * Khởi động server
 */
async function startServer() {
  await connectDB()
  app.listen(PORT, '0.0.0.0', () => {
    console.log(`✅ Connected to MongoDB`)
    console.log(`🚀 Server running on http://0.0.0.0:${PORT}`)
  })
}
startServer()