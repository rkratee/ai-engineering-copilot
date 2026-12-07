import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { deleteDocument, listDocuments, uploadDocument } from './api'
import type { DocumentItem } from './api'

export default function Documents() {
    const [docs, setDocs] = useState<DocumentItem[]>([])
    const [file, setFile] = useState<File | null>(null)
    const [notice, setNotice] = useState<{ text: string; kind: 'error' | 'success' } | null>(null)

    async function refresh() {
        try {
            setDocs(await listDocuments())
        } catch (e) {
            setNotice({ text: (e as Error).message, kind: 'error' })
        }
    }

    useEffect(() => {
        refresh()
    }, [])

    useEffect(() => {
        const pending = docs.some((d) => d.status === 'UPLOADED' || d.status === 'PROCESSING')
        if (!pending) {
            setNotice((n) => (n?.kind === 'success' ? null : n))
            return
        }
        const timer = setInterval(refresh, 3000)
        return () => clearInterval(timer)
    }, [docs])

    async function handleUpload(e: FormEvent) {
        e.preventDefault()
        if (!file) return
        try {
            await uploadDocument(file)
            setNotice({ text: 'Uploaded. Processing will take a few seconds.', kind: 'success' })
            setFile(null)
            await refresh()
        } catch (err) {
            setNotice({ text: (err as Error).message, kind: 'error' })
        }
    }

    async function handleDelete(id: string) {
        try {
            await deleteDocument(id)
            await refresh()
        } catch (err) {
            setNotice({ text: (err as Error).message, kind: 'error' })
        }
    }

    return (
        <div>
            <form onSubmit={handleUpload}>
                <label className="field">
                    <span>Upload a PDF or Word file</span>
                    <input
                        type="file"
                        accept=".pdf,.docx"
                        onChange={(e) => setFile(e.target.files?.[0] ?? null)}
                    />
                </label>
                <button type="submit" className="btn-primary" disabled={!file}>Upload</button>
            </form>

            {notice && <div className={`msg ${notice.kind}`}>{notice.text}</div>}

            <h2 className="subtitle">Your documents</h2>
            {docs.length === 0 && <p className="subtitle">No documents yet.</p>}
            {docs.map((d) => (
                <div className="profile" key={d.id}>
                    <strong>{d.fileName}</strong> ({d.status})
                    <button
                        type="button"
                        className="btn-secondary"
                        onClick={() => handleDelete(d.id)}
                    >
                        Delete
                    </button>
                </div>
            ))}
        </div>
    )
}