import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { aiErrorMessage } from "../services/ai.service";
import type { AiChatRequest, AiChatRole, AiMessage } from "../types/ai.types";
import {
  useAiChat,
  useAiConversationActions,
  useAiConversationMessages,
  useAiPermissions,
} from "./useAi";
import { useAiContext, useAiScreenContext } from "./useAiContext";

const MAX_FILE_BYTES = 10 * 1024 * 1024;

export type UiMessage = {
  key: string;
  role: AiChatRole;
  content: string;
  error?: boolean;
  pending?: boolean;
  /** Arquivo enviado nesta conversa (só enquanto a tela está aberta), para salvar depois. */
  file?: File;
  /** Mensagem gravada: traz custo, apuração e avaliação. */
  saved?: AiMessage;
};

type Options = {
  /** Conversa aberta pela URL. */
  conversationId?: string | null;
  /** Texto inicial do campo (ex.: "Perguntar ao assistente" de um cartão). */
  draft?: string;
  /** A primeira mensagem criou a conversa no servidor. */
  onCreated?: (conversationId: string) => void;
};

/**
 * Estado de uma conversa com o assistente (AI-04), usado na tela cheia e no painel flutuante.
 * Um envio por vez; a resposta pendente vira a resposta, o erro ou a nova tentativa.
 */
export function useAiChatSession({ conversationId = null, draft = "", onCreated }: Options = {}) {
  const { user } = useAuth();
  const { canChat } = useAiPermissions();
  const context = useAiContext();
  const screenContext = useAiScreenContext();
  const queryClient = useQueryClient();
  const chat = useAiChat();

  const enabled = !!user?.companyId && canChat;
  const processing = chat.isPending;

  const [activeId, setActiveId] = useState<string | null>(conversationId);
  const [messages, setMessages] = useState<UiMessage[]>([]);
  const [input, setInput] = useState(draft);
  const [attachment, setAttachment] = useState<File | null>(null);
  /** Última requisição que falhou, para o botão "Tentar de novo". */
  const [failed, setFailed] = useState<{ request: AiChatRequest; key: string } | null>(null);
  const seededRef = useRef<string | null>(null);

  const history = useAiConversationMessages(activeId, enabled);
  const { data: actions = [] } = useAiConversationActions(activeId, enabled);

  useEffect(() => {
    // Espera a busca terminar: o cache pode ser de antes das últimas mensagens.
    if (!activeId || history.isFetching || !history.data || seededRef.current === activeId) return;
    seededRef.current = activeId;
    setMessages(
      history.data.map((m) => ({ key: m.id, role: m.role, content: m.content, saved: m })),
    );
  }, [activeId, history.isFetching, history.data]);

  const run = useCallback(
    (request: AiChatRequest, key: string) => {
      const replace = (message: UiMessage) =>
        setMessages((prev) => prev.map((m) => (m.key === key ? message : m)));
      setFailed(null);
      chat.mutate(request, {
        onSuccess: (res) => {
          if (!request.conversationId) {
            // A conversa já está na tela: o histórico recém-criado não precisa repor as mensagens.
            seededRef.current = res.conversationId;
            onCreated?.(res.conversationId);
          }
          setActiveId(res.conversationId);
          queryClient.invalidateQueries({
            queryKey: ["ai", "conversations", res.conversationId, "actions"],
          });
          queryClient.invalidateQueries({ queryKey: ["ai", "wallet"] });
          replace({
            key,
            role: "assistant",
            content: res.message,
            file: request.file ?? undefined,
            saved: res.reply ?? undefined,
          });
        },
        onError: (error: Error) => {
          replace({ key, role: "assistant", content: aiErrorMessage(error), error: true });
          setFailed({ request, key });
        },
      });
    },
    [chat, onCreated, queryClient],
  );

  const send = useCallback(
    (text: string) => {
      const trimmed = text.trim();
      const file = attachment;
      if ((!trimmed && !file) || processing) return;
      const stamp = Date.now();
      const key = `assistant-${stamp}`;
      setMessages((prev) => [
        ...prev,
        {
          key: `user-${stamp}`,
          role: "user",
          content: file ? `${trimmed}\n\n[Arquivo: ${file.name}]` : trimmed,
        },
        { key, role: "assistant", content: "", pending: true },
      ]);
      setInput("");
      setAttachment(null);
      run(
        {
          message: trimmed,
          conversationId: activeId,
          context: context ?? screenContext,
          ...(file ? { file } : {}),
        },
        key,
      );
    },
    [activeId, attachment, context, processing, run, screenContext],
  );

  const submit = useCallback(
    (event: FormEvent) => {
      event.preventDefault();
      send(input);
    },
    [input, send],
  );

  const retry = useCallback(() => {
    if (!failed || processing) return;
    setMessages((prev) =>
      prev.map((m) =>
        m.key === failed.key ? { key: m.key, role: "assistant", content: "", pending: true } : m,
      ),
    );
    run(failed.request, failed.key);
  }, [failed, processing, run]);

  const attach = useCallback((file: File | undefined) => {
    if (!file) return;
    if (file.size > MAX_FILE_BYTES) {
      toast.error("O arquivo passa de 10 MB.");
      return;
    }
    setAttachment(file);
  }, []);

  return {
    enabled,
    context,
    conversationId: activeId,
    messages,
    loadingHistory: !!activeId && messages.length === 0 && history.isFetching,
    historyFailed: !!activeId && messages.length === 0 && !!history.isError,
    actions,
    processing,
    input,
    setInput,
    attachment,
    attach,
    removeAttachment: () => setAttachment(null),
    send,
    submit,
    retryKey: failed?.key ?? null,
    retry,
  };
}

export type AiChatSession = ReturnType<typeof useAiChatSession>;
