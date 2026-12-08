import { BACKEND } from '../../demos.config'
import { createClient } from './http'

const http = createClient(BACKEND.proxyPrefix)

const SIMILARITY_PATH = '/stage/04/embedding/similarity'
const SPLIT_PATH = '/stage/04/split'

/** 两句话的向量对比结果，字段与后端 SimilarityResponse 一一对应 */
export interface SimilarityResponse {
  /** 向量维度，BGE-small-zh 固定 512 */
  dimension: number
  /** 余弦相似度，1.0 同一句 / 0.7~0.9 同义 / 0.3 以下无关 */
  cosine: number
  /** 第一段文本向量的前 8 维 */
  aHead: number[]
  /** 第二段文本向量的前 8 维 */
  bHead: number[]
}

export interface SimilarityRequest {
  a: string
  b: string
}

/** 单块视图，字段与后端 SplitResponse.ChunkView 一一对应 */
export interface ChunkView {
  /** 块序号，从 0 开始 */
  index: number
  /** 这一块的字符数 */
  chars: number
  /** 前 40 字 */
  head: string
  /** 后 20 字 */
  tail: string
}

/** 切块实验结果，字段与后端 SplitResponse 一一对应 */
export interface SplitResponse {
  file: string
  /** recursive 或 paragraph */
  strategy: string
  chunkSize: number
  overlap: number
  totalChunks: number
  chunks: ChunkView[]
}

export interface SplitRequest {
  file: string
  chunkSize: number
  overlap: number
  /** recursive 或 paragraph */
  strategy: string
}

export const ragApi = {
  similarity: (payload: SimilarityRequest) =>
    http.post<SimilarityResponse>(SIMILARITY_PATH, payload).then((r) => r.data),

  split: (payload: SplitRequest) => http.post<SplitResponse>(SPLIT_PATH, payload).then((r) => r.data),
}
