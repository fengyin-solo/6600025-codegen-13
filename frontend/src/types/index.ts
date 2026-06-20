export interface CanFrame {
  id: string;
  timestamp: number;
  arbitrationId: number;
  dlc: number;
  data: string;
  decoded: Record<string, number>;
  direction: 'RX' | 'TX';
}

export interface DbcSignal {
  name: string;
  startBit: number;
  bitLength: number;
  factor: number;
  offset: number;
  unit: string;
  minValue: number;
  maxValue: number;
  messageId: number;
}

export interface DbcMessage {
  id: number;
  name: string;
  dlc: number;
  sender: string;
  signals: DbcSignal[];
}

export interface BusStats {
  totalFrames: number;
  rxCount: number;
  txCount: number;
  errorCount: number;
  busLoad: number;
  lastUpdate: number;
}

export interface SignalStats {
  name: string;
  unit: string;
  avgValue: number;
  minValue: number;
  maxValue: number;
  latestValue: number;
  sampleCount: number;
  abnormalCount: number;
  abnormalRate: number;
}

export interface MaintenanceRecord {
  id: string;
  name: string;
  description: string;
  timestamp: number;
  type: 'before' | 'after';
  signalStats: SignalStats[];
  frameCount: number;
  duration: number;
}

export interface SignalComparison {
  name: string;
  unit: string;
  beforeAvg: number;
  afterAvg: number;
  changePercent: number;
  beforeAbnormalRate: number;
  afterAbnormalRate: number;
  status: 'improved' | 'worsened' | 'stable' | 'resolved';
  description: string;
}

export interface MaintenanceReport {
  id: string;
  name: string;
  createdAt: number;
  beforeRecord: MaintenanceRecord;
  afterRecord: MaintenanceRecord;
  signalComparisons: SignalComparison[];
  resolvedAnomalies: string[];
  improvedSignals: string[];
  worsenedSignals: string[];
  stableSignals: string[];
  attentionNeeded: {
    signal: string;
    issue: string;
    severity: 'low' | 'medium' | 'high';
  }[];
  overallAssessment: string;
  recommendations: string[];
}
