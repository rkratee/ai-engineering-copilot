import { useState } from 'react'
import type { FormEvent } from 'react'
import { askStream } from './api'
import ReactMarkdown from 'react-markdown'

export default function Chat() {
    const [question, setQuestion] = useState('')
    const [answer, setAnswer] = useState('')
    const [pages, setPages] = useState<number[]>([])
    const [loading, setLoading] = useState(false)
    const [error, setError] = useState<string | null>(null)

    async function handleAsk(e: FormEvent) {
        e.preventDefault()
        if (!question.trim() || loading) return
        setAnswer('')
        setPages([])
        setError(null)
        setLoading(true)
        try {
            await askStream(question, (name, data) => {
                if (name === 'answer') {
                    setAnswer((prev) => prev + data)
                } else if (name === 'pages') {
                    setPages(JSON.parse(data))
                } else if (name === 'error') {
                    setError(data)
                }
            })
        } catch (err) {
            setError((err as Error).message)
        } finally {
            setLoading(false)
        }
    }

    return (
        <div>
            <h2 className="subtitle">Ask your documents</h2>
            <form onSubmit={handleAsk}>
                <label className="field">
                    <span>Your question</span>
                    <input
                        type="text"
                        value={question}
                        onChange={(e) => setQuestion(e.target.value)}
                    />
                </label>
                <button type="submit" className="btn-primary" disabled={loading || !question.trim()}>
                    {loading ? 'Thinking...' : 'Ask'}
                </button>
            </form>

            {error && <div className="msg error">{error}</div>}
            {answer && (
                <div className="profile answer">
                    <ReactMarkdown>{answer}</ReactMarkdown>
                </div>
            )}
            {pages.length > 0 && <p className="subtitle">Pages checked: {pages.join(', ')}</p>}
        </div>
    )
}