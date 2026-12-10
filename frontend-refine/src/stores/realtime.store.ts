import { create } from "zustand";

type RealtimeState = {
  /** Há conexão em tempo real: as consultas periódicas viram só uma garantia. */
  connected: boolean;
  setConnected: (connected: boolean) => void;
};

export const useRealtimeStore = create<RealtimeState>((set) => ({
  connected: false,
  setConnected: (connected) => set({ connected }),
}));
