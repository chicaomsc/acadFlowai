import { mockDb } from '@/shared/mocks/database'
import { resolveProjectId } from '@/shared/services/active-project.service'
import { apiClient } from '@/shared/services/api-client'
import type { AISkill, AiSuggestion, ChapterDiagnostic, ChapterDiagnosticMetric, SelectionSuggestion, SelectionSuggestionIssue } from '@/shared/types/contracts'

export interface AiAssistantPayload {
  skills: AISkill[]
  suggestedPrompts: string[]
}

export async function getAiAssistantPayload(): Promise<AiAssistantPayload> {
  return apiClient.get('/ai-assistant', () => ({
    skills: mockDb.aiSkills,
    suggestedPrompts: [
      'Sugira um tema mais delimitado para IA na educação superior.',
      'Revise este objetivo geral com linguagem mais acadêmica.',
      'Monte uma sequência de capítulos para uma pesquisa qualitativa.',
    ],
  }))
}

export async function getAiSuggestions(projectId?: string, chapterId?: string): Promise<AiSuggestion[]> {
  return apiClient.get('/ai-suggestions', () =>
    mockDb.aiSuggestions.filter((suggestion) => {
      const resolvedProjectId = resolveProjectId(projectId)
      const matchesProject = !resolvedProjectId || suggestion.projectId === resolvedProjectId
      const matchesChapter = !chapterId || suggestion.chapterId === chapterId || !suggestion.chapterId
      return matchesProject && matchesChapter
    }),
  )
}

const metricLabels: Record<ChapterDiagnosticMetric['key'], string> = {
  clarity: 'Clareza',
  academicLanguage: 'Linguagem acadêmica',
  coherence: 'Coerência',
  references: 'Uso de referências',
  structure: 'Estrutura',
}

function clampScore(value: unknown, fallback = 0) {
  const numeric = typeof value === 'number' ? value : Number(value)
  if (!Number.isFinite(numeric)) return fallback
  return Math.max(0, Math.min(100, Math.round(numeric)))
}

function normalizeTextList(value: unknown): string[] {
  if (!Array.isArray(value)) return []
  return value
    .map((item) => {
      if (typeof item === 'string') return item
      if (item && typeof item === 'object' && 'text' in item && typeof item.text === 'string') return item.text
      if (item && typeof item === 'object' && 'description' in item && typeof item.description === 'string') return item.description
      return ''
    })
    .map((item) => item.trim())
    .filter(Boolean)
}

function normalizeMetric(key: ChapterDiagnosticMetric['key'], value: unknown): ChapterDiagnosticMetric {
  const rawScore = value && typeof value === 'object' && 'score' in value ? value.score : value
  const rawLabel = value && typeof value === 'object' && 'label' in value && typeof value.label === 'string'
    ? value.label
    : metricLabels[key]

  return {
    key,
    label: rawLabel,
    score: clampScore(rawScore),
  }
}

export function normalizeChapterDiagnostic(payload: unknown): ChapterDiagnostic {
  const source = payload && typeof payload === 'object' ? payload as Record<string, unknown> : {}
  const metricsSource = source.metrics && typeof source.metrics === 'object'
    ? source.metrics as Record<string, unknown>
    : source

  const metrics: ChapterDiagnosticMetric[] = [
    normalizeMetric('clarity', metricsSource.clarity ?? metricsSource.clareza),
    normalizeMetric('academicLanguage', metricsSource.academicLanguage ?? metricsSource.academic_language ?? metricsSource.linguagemAcademica),
    normalizeMetric('coherence', metricsSource.coherence ?? metricsSource.coerencia),
    normalizeMetric('references', metricsSource.references ?? metricsSource.referenceUse ?? metricsSource.usoReferencias),
    normalizeMetric('structure', metricsSource.structure ?? metricsSource.estrutura),
  ]

  return {
    score: clampScore(source.score ?? source.overallScore ?? source.scoreGeral),
    metrics,
    strengths: normalizeTextList(source.strengths ?? source.strongPoints ?? source.pontosFortes),
    weaknesses: normalizeTextList(source.weaknesses ?? source.weakPoints ?? source.pontosFracos ?? source.pointsToImprove),
    suggestions: normalizeTextList(source.suggestions ?? source.sugestoes),
  }
}

export async function analyzeChapterDiagnostic(projectId: string, chapterId: string): Promise<ChapterDiagnostic> {
  const fallback = () => {
    const chapter = mockDb.chapters.find((item) => item.id === chapterId && item.projectId === resolveProjectId(projectId))
    const wordCount = chapter?.wordCount ?? 0
    const hasReferences = mockDb.citations.some((citation) => citation.chapterId === chapterId)
    const hasStructure = Boolean(chapter?.content.includes('\n\n'))

    return normalizeChapterDiagnostic({
      score: Math.min(92, Math.max(58, 68 + Math.round(wordCount / 45) + (hasReferences ? 8 : 0))),
      metrics: {
        clarity: wordCount > 120 ? 84 : 68,
        academicLanguage: 78,
        coherence: hasStructure ? 82 : 66,
        references: hasReferences ? 88 : 52,
        structure: hasStructure ? 80 : 61,
      },
      strengths: [
        'O capítulo apresenta recorte temático identificável.',
        'A argumentação inicial sustenta continuidade para revisão acadêmica.',
      ],
      weaknesses: [
        hasReferences ? 'Algumas transições podem ficar mais explícitas.' : 'O capítulo ainda precisa de apoio bibliográfico citado.',
        'Revise a progressão entre parágrafos para reduzir saltos argumentativos.',
      ],
      suggestions: [
        'Reforce a conexão entre problema, objetivo e justificativa.',
        'Inclua referências centrais nos trechos que sustentam conceitos-chave.',
      ],
    })
  }

  const response = await apiClient.post<unknown, ChapterDiagnostic>(`/projects/${projectId}/ai/chapter-diagnostic`, {
    body: { chapterId },
    fallback,
  })

  return normalizeChapterDiagnostic(response)
}

export interface SelectionSuggestionInput {
  selectedText: string
  selectionContextBefore: string
  selectionContextAfter: string
}

function normalizeSeverity(value: unknown): SelectionSuggestionIssue['severity'] {
  if (value === 'high' || value === 'alta') return 'high'
  if (value === 'medium' || value === 'media' || value === 'média') return 'medium'
  return 'low'
}

function normalizeSelectionIssues(value: unknown): SelectionSuggestionIssue[] {
  if (!Array.isArray(value)) return []

  return value.map((item, index) => {
    const source = item && typeof item === 'object' ? item as Record<string, unknown> : {}
    return {
      id: typeof source.id === 'string' ? source.id : `issue-${index + 1}`,
      type: typeof source.type === 'string' ? source.type : typeof source.tipo === 'string' ? source.tipo : 'Revisão',
      severity: normalizeSeverity(source.severity ?? source.severidade),
      comment: typeof source.comment === 'string'
        ? source.comment
        : typeof source.comentario === 'string'
          ? source.comentario
          : '',
      suggestion: typeof source.suggestion === 'string'
        ? source.suggestion
        : typeof source.sugestao === 'string'
          ? source.sugestao
          : '',
    }
  }).filter((issue) => issue.comment || issue.suggestion)
}

export function normalizeSelectionSuggestion(payload: unknown): SelectionSuggestion {
  const source = payload && typeof payload === 'object' ? payload as Record<string, unknown> : {}

  return {
    summary: typeof source.summary === 'string'
      ? source.summary
      : typeof source.resumo === 'string'
        ? source.resumo
        : '',
    issues: normalizeSelectionIssues(source.issues ?? source.itens ?? source.problemas),
  }
}

export async function suggestSelectionImprovements(
  projectId: string,
  chapterId: string,
  input: SelectionSuggestionInput,
): Promise<SelectionSuggestion> {
  const fallback = () => normalizeSelectionSuggestion({
    summary: 'Sugestões pontuais para melhorar clareza, precisão acadêmica e continuidade do trecho selecionado.',
    issues: [
      {
        id: 'selection-issue-1',
        type: 'Clareza',
        severity: 'medium',
        comment: 'O trecho pode explicitar melhor a relação entre conceito e recorte da pesquisa.',
        suggestion: 'Reescreva a frase destacando o conceito central e sua aplicação direta ao objetivo do capítulo.',
      },
      {
        id: 'selection-issue-2',
        type: 'Linguagem acadêmica',
        severity: 'low',
        comment: 'Algumas formulações podem ficar mais precisas.',
        suggestion: 'Substitua expressões genéricas por termos acadêmicos específicos do campo investigado.',
      },
    ],
  })

  const response = await apiClient.post<unknown, SelectionSuggestion>(`/projects/${projectId}/chapters/${chapterId}/ai/suggest-selection`, {
    body: input,
    fallback,
  })

  return normalizeSelectionSuggestion(response)
}
