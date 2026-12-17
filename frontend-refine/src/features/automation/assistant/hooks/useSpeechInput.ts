import { useCallback, useEffect, useRef, useState } from "react";
import { toast } from "sonner";

/** Parte da Web Speech API que usamos; o TypeScript não traz esses tipos. */
type Recognition = {
  lang: string;
  onresult: (event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void;
  onerror: (event: { error: string }) => void;
  onend: () => void;
  start: () => void;
  stop: () => void;
  abort: () => void;
};
type RecognitionWindow = Window & {
  SpeechRecognition?: new () => Recognition;
  webkitSpeechRecognition?: new () => Recognition;
};

/** Ditado pelo microfone do navegador. {@code supported} falso = navegador sem o recurso. */
export function useSpeechInput(onText: (text: string) => void) {
  const [supported, setSupported] = useState(false);
  const [listening, setListening] = useState(false);
  const recognition = useRef<Recognition | null>(null);

  useEffect(() => {
    const w = window as RecognitionWindow;
    setSupported(!!(w.SpeechRecognition ?? w.webkitSpeechRecognition));
    return () => recognition.current?.abort();
  }, []);

  const toggle = useCallback(() => {
    if (listening) {
      recognition.current?.stop();
      return;
    }
    const w = window as RecognitionWindow;
    const Api = w.SpeechRecognition ?? w.webkitSpeechRecognition;
    if (!Api) return;
    const next = new Api();
    next.lang = "pt-BR";
    next.onresult = (event) => onText(event.results[0][0].transcript);
    next.onerror = (event) => {
      if (event.error === "not-allowed") {
        toast.error("Libere o microfone nas permissões do navegador.");
      }
    };
    next.onend = () => setListening(false);
    recognition.current = next;
    next.start();
    setListening(true);
  }, [listening, onText]);

  return { supported, listening, toggle };
}
