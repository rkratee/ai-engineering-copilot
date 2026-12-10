const TOKEN_KEY = 'token'

export const getToken = () => localStorage.getItem(TOKEN_KEY)
export const setToken = (t: string) => localStorage.setItem(TOKEN_KEY, t)
export const clearToken = () => localStorage.removeItem(TOKEN_KEY)

async function request(path: string, options: RequestInit = {}) {
    const token = getToken()
    const isForm = options.body instanceof FormData
    const res = await fetch(path, {
        ...options,
        headers: {
            ...(isForm ? {} : { 'Content-Type': 'application/json' }),
            ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
    })
    const body = await res.json().catch(() => ({}))
    if (!res.ok) {
        throw new Error(body.error ?? (Object.values(body).join(', ') || 'Request failed'))
    }
    return body
}

const post = (path: string, email: string, password: string) =>
    request(path, { method: 'POST', body: JSON.stringify({ email, password }) })

export const register = (email: string, password: string) => post('/api/auth/register', email, password)
export const login = (email: string, password: string) => post('/api/auth/login', email, password)
export const me = () => request('/api/me')

export type DocumentItem = {
    id: string
    fileName: string
    sizeBytes: number
    status: string
    createdAt: string
}

export const listDocuments = (): Promise<DocumentItem[]> => request('/api/documents')

export const uploadDocument = (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return request('/api/documents', { method: 'POST', body: form })
}

export const deleteDocument = (id: string) =>
    request(`/api/documents/${id}`, { method: 'DELETE' })

export async function askStream(
    question: string,
    onEvent: (name: string, data: string) => void,
) {
    const res = await fetch('/api/ask/stream', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            Authorization: `Bearer ${getToken()}`,
        },
        body: JSON.stringify({ question }),
    })
    if (res.status === 429) {
        const wait = res.headers.get('Retry-After')
        throw new Error(
            wait
                ? `Too many questions. Please try again in ${wait} seconds.`
                : 'Too many questions. Please wait a moment and try again.'
        )
    }
    if (!res.ok || !res.body) {
        throw new Error('Request failed')
    }

    const reader = res.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''

    while (true) {
        const { done, value } = await reader.read()
        if (done) break
        buffer += decoder.decode(value, { stream: true })

        const events = buffer.split('\n\n')
        buffer = events.pop() ?? ''

        for (const raw of events) {
            let name = 'message'
            const dataLines: string[] = []
            for (const line of raw.split('\n')) {
                if (line.startsWith('event:')) name = line.slice(6).trim()
                if (line.startsWith('data:')) dataLines.push(line.slice(5))
            }
            onEvent(name, dataLines.join('\n'))
        }
    }
}