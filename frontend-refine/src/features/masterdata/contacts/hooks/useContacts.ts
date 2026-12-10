import { useQuery, useMutation } from "@tanstack/react-query";
import { useMutationDefaults } from "@/lib/query/mutation-utils";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { ContactService } from "../services/contact.service";
import { t } from "@/i18n";
import type {
  ContactProfileRequest,
  CreateContactRequest,
  UpdateContactRequest,
} from "../types/contact.types";

export function useSearchContacts(companyId: string | null, query: string) {
  return useQuery({
    queryKey: ["contacts-search", companyId, query],
    queryFn: () => ContactService.search(companyId as string, query),
    enabled: !!companyId && query.length >= 2,
  });
}

export function useContacts(companyId: string | null) {
  return useQuery({
    queryKey: ["contacts", companyId],
    queryFn: () => ContactService.list(companyId as string),
    enabled: !!companyId,
  });
}

export function useContact(companyId: string | null, contactId: string | null) {
  return useQuery({
    queryKey: ["contact", companyId, contactId],
    queryFn: () => ContactService.findById(companyId as string, contactId as string),
    enabled: !!companyId && !!contactId,
  });
}

export function useCustomer360(companyId: string | null, contactId: string | null) {
  return useQuery({
    queryKey: ["customer360", companyId, contactId],
    queryFn: () => ContactService.customer360(companyId as string, contactId as string),
    enabled: !!companyId && !!contactId,
  });
}

/** Ficha de relacionamento: autorização, carteira, número preferido e etiquetas. */
export function useContactProfile(companyId: string | null, contactId: string | null) {
  return useQuery({
    queryKey: ["contact-profile", companyId, contactId],
    queryFn: () => ContactService.profile(companyId as string, contactId as string),
    enabled: !!companyId && !!contactId,
  });
}

/** Etiquetas em uso na empresa. */
export function useContactTags(companyId: string | null) {
  return useQuery({
    queryKey: ["contact-tags", companyId],
    queryFn: () => ContactService.listTags(companyId as string),
    enabled: !!companyId,
    staleTime: 60_000,
  });
}

export function useUpdateContactProfile(companyId: string | null, contactId: string) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (data: ContactProfileRequest) =>
      ContactService.updateProfile(companyId as string, contactId, data),
    onSuccess: onSuccess({
      successMessage: t("toast.profile.ok"),
      invalidateKeys: invalidateContactsKeys(companyId),
    }),
    onError: onError({ errorMessage: t("toast.profile.error") }),
  });
}

export function useSetContactTags(companyId: string | null, contactId: string) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (names: string[]) => ContactService.setTags(companyId as string, contactId, names),
    onSuccess: onSuccess({
      // A lista de conversas pode estar filtrada por etiqueta.
      invalidateKeys: [
        ...invalidateContactsKeys(companyId),
        ["contact-tags", companyId],
        ["omnichannel", "conversations"],
      ],
    }),
    onError: onError({ errorMessage: t("toast.tags.error") }),
  });
}

function invalidateContactsKeys(companyId: string | null): unknown[][] {
  return [
    ["contact-profile", companyId],
    ["contacts", companyId],
    ["contact", companyId],
    ["customer360", companyId],
  ];
}

export function useCreateContact(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (data: CreateContactRequest) => ContactService.create(companyId as string, data),
    onSuccess: onSuccess({
      successMessage: "Contato criado",
      invalidateKeys: invalidateContactsKeys(companyId),
    }),
    onError: onError({ errorMessage: "Erro ao criar contato" }),
  });
}

export function useUpdateContact(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: ({ id, data }: { id: string; data: UpdateContactRequest }) =>
      ContactService.update(companyId as string, id, data),
    onSuccess: onSuccess({
      successMessage: "Contato atualizado",
      invalidateKeys: invalidateContactsKeys(companyId),
    }),
    onError: onError({ errorMessage: "Erro ao atualizar contato" }),
  });
}

export function useDeleteContact(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (id: string) => ContactService.delete(companyId as string, id),
    onSuccess: onSuccess({
      successMessage: "Contato excluído",
      invalidateKeys: invalidateContactsKeys(companyId),
    }),
    onError: onError({ errorMessage: "Erro ao excluir contato" }),
  });
}

export function useContactPermissions() {
  const { can } = useAuthorization();
  return {
    canCreate: can("contact:create"),
    canUpdate: can("contact:update"),
    canDelete: can("contact:delete"),
  };
}
