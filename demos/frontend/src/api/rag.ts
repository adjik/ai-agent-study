import { BACKEND } from '../../demos.config'
import { createClient } from './http'

const http = createClient(BACKEND.proxyPrefix)

const SIMILARITY_PATH = '/stage/04/embedding/similarity'
const SPLIT_PATH = '/stage/04/split'
const RETRIEVE_PATH = '/stage/04/retrieve'
const INGEST_PATH = '/stage/04/ingest'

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

/** 单条检索命中，字段与后端 RetrieveResponse.MatchView 一一对应 */
export interface MatchView {
  /** 排名，从 1 开始。第 1 名错了，答案基本就错了 */
  rank: number
  /** 余弦相似度 */
  score: number
  /** 块来自哪个文件 */
  file: string
  /** 部门，第 7 天用它做检索前过滤 */
  dept: string
  /** 块的字符数 */
  chars: number
  /** 块的完整原文 */
  text: string
}

/** 检索结果，字段与后端 RetrieveResponse 一一对应 */
export interface RetrieveResponse {
  question: string
  topK: number
  minScore: number
  /** 过了门槛的块数。为 0 说明门槛太高或库里真没有 */
  totalMatches: number
  matches: MatchView[]
}

export interface RetrieveRequest {
  question: string
  topK: number
  /** 相似度硬门槛。设太高会出现「明明库里有，却检索不到」 */
  minScore: number
}

/** 重建向量库的结果，字段与后端 IngestService.IngestResult 一一对应 */
export interface IngestResponse {
  /** 本次写入的块数 */
  indexed: number
  /** A(redis) 或 B(local-file)。换仓库换的就是这个 */
  mode: string
  /** 数据落在哪：Redis 索引名或本地文件绝对路径 */
  location: string
  /** 入库后库里一共多少条。和 indexed 对不上说明有旧数据没清干净 */
  total: number
}

export const ragApi = {
  similarity: (payload: SimilarityRequest) =>
    http.post<SimilarityResponse>(SIMILARITY_PATH, payload).then((r) => r.data),

  split: (payload: SplitRequest) => http.post<SplitResponse>(SPLIT_PATH, payload).then((r) => r.data),

  retrieve: (payload: RetrieveRequest) =>
    http.post<RetrieveResponse>(RETRIEVE_PATH, payload).then((r) => r.data),

  ingest: () => http.post<IngestResponse>(INGEST_PATH).then((r) => r.data),
}
