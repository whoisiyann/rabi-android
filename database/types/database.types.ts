export type Json =
  | string
  | number
  | boolean
  | null
  | { [key: string]: Json | undefined }
  | Json[]

export type Database = {
  public: {
    Tables: {
      towns: {
        Row: {
          display_name: string
          id: string
          is_published: boolean
          province: string
        }
        ComputedFields: never
        Insert: {
          display_name: string
          id: string
          is_published?: boolean
          province?: string
        }
        Update: {
          display_name?: string
          id?: string
          is_published?: boolean
          province?: string
        }
        Relationships: []
      }
    }
    Views: {
      [_ in never]: never
    }
    Functions: {
      admin_activity: { Args: { p_cursor?: number }; Returns: Json }
      archive_content: {
        Args: {
          p_expected_version: number
          p_item_version: number
          p_version_id: string
        }
        Returns: Json
      }
      content_admin: { Args: { p_cursor?: number }; Returns: Json }
      directory_admin: { Args: { p_cursor?: number }; Returns: Json }
      get_center: { Args: { p_center_id: string }; Returns: Json }
      get_checker: { Args: { p_locale: string }; Returns: Json }
      get_notice: {
        Args: { p_locale: string; p_payload_version?: number }
        Returns: Json
      }
      get_receipt: { Args: { p_referral_id: string }; Returns: Json }
      list_centers: {
        Args: {
          p_cursor?: number
          p_eligible_only?: boolean
          p_search?: string
          p_town_id?: string
          p_type?: string
        }
        Returns: Json
      }
      list_guides: {
        Args: { p_cursor?: number; p_locale: string; p_topic?: string }
        Returns: Json
      }
      list_posts: {
        Args: { p_cursor?: number; p_locale: string }
        Returns: Json
      }
      lookup_referral: { Args: { p_request_id: string }; Returns: Json }
      manage_staff: {
        Args: {
          p_active: boolean
          p_center_id: string
          p_email: string
          p_expected_version: number
          p_name: string
        }
        Returns: Json
      }
      my_portal: { Args: Record<PropertyKey, never>; Returns: Json }
      publish_content: {
        Args: {
          p_expected_version: number
          p_item_version: number
          p_review_date: string
          p_reviewer_name: string
          p_valid_through?: string
          p_version_id: string
        }
        Returns: Json
      }
      referral_counts: {
        Args: { p_center_id?: string; p_day: string }
        Returns: Json
      }
      save_center: {
        Args: {
          p_accreditation: string
          p_address: string
          p_center_id: string
          p_expected_version: number
          p_hours: Json
          p_latitude?: number
          p_longitude?: number
          p_name: string
          p_phone: string
          p_registry_ref: string
          p_town_id: string
          p_type: string
        }
        Returns: Json
      }
      save_content: {
        Args: {
          p_body: Json
          p_expected_version: number
          p_guide_id?: string
          p_item_id: string
          p_kind: string
          p_locale: string
          p_sources: Json
          p_title: string
          p_topic: string
        }
        Returns: Json
      }
      set_center_access: {
        Args: {
          p_accepting: boolean
          p_active: boolean
          p_center_id: string
          p_expected_version: number
          p_participating: boolean
          p_published: boolean
        }
        Returns: Json
      }
      staff_accounts: { Args: { p_cursor?: number }; Returns: Json }
      staff_activity: { Args: { p_cursor?: number }; Returns: Json }
      staff_case: { Args: { p_referral_id: string }; Returns: Json }
      staff_event: {
        Args: {
          p_action: string
          p_action_id: string
          p_evidence?: Json
          p_expected_version: number
          p_referral_id: string
        }
        Returns: Json
      }
      staff_handoff: {
        Args: {
          p_expected_version: number
          p_purpose: string
          p_referral_id: string
        }
        Returns: Json
      }
      staff_queue: {
        Args: {
          p_active_only?: boolean
          p_category?: string
          p_cursor?: number
          p_date?: string
          p_search?: string
          p_state?: string
        }
        Returns: Json
      }
      staff_report_vaccine: {
        Args: {
          p_center_id: string
          p_expected_version: number
          p_note?: string
          p_status: string
        }
        Returns: Json
      }
      staff_update_center: {
        Args: {
          p_center_id: string
          p_expected_version: number
          p_hours?: Json
          p_phone?: string
        }
        Returns: Json
      }
      submit_referral: { Args: { p_payload: Json }; Returns: Json }
      town_coverage: { Args: Record<PropertyKey, never>; Returns: Json }
      verify_center: {
        Args: { p_center_id: string; p_expected_version: number }
        Returns: Json
      }
    }
    Enums: {
      [_ in never]: never
    }
    CompositeTypes: {
      [_ in never]: never
    }
  }
}

type DatabaseWithoutInternals = Omit<Database, '__InternalSupabase'>

type DefaultSchema = DatabaseWithoutInternals[Extract<keyof Database, 'public'>]

export type Tables<
  DefaultSchemaTableNameOrOptions extends
    | keyof (DefaultSchema['Tables'] & DefaultSchema['Views'])
    | { schema: keyof DatabaseWithoutInternals },
  TableName extends (DefaultSchemaTableNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals
  }
    ? keyof (DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions['schema']]['Tables'] &
        DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions['schema']]['Views'])
    : never) = never,
> = DefaultSchemaTableNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals
}
  ? (DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions['schema']]['Tables'] &
      DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions['schema']]['Views'])[TableName] extends {
      Row: infer R
    }
    ? R
    : never
  : DefaultSchemaTableNameOrOptions extends keyof (DefaultSchema['Tables'] &
        DefaultSchema['Views'])
    ? (DefaultSchema['Tables'] &
        DefaultSchema['Views'])[DefaultSchemaTableNameOrOptions] extends {
        Row: infer R
      }
      ? R
      : never
    : never

export type TablesInsert<
  DefaultSchemaTableNameOrOptions extends
    keyof DefaultSchema['Tables'] | { schema: keyof DatabaseWithoutInternals },
  TableName extends (DefaultSchemaTableNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals
  }
    ? keyof DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions['schema']]['Tables']
    : never) = never,
> = DefaultSchemaTableNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals
}
  ? DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions['schema']]['Tables'][TableName] extends {
      Insert: infer I
    }
    ? I
    : never
  : DefaultSchemaTableNameOrOptions extends keyof DefaultSchema['Tables']
    ? DefaultSchema['Tables'][DefaultSchemaTableNameOrOptions] extends {
        Insert: infer I
      }
      ? I
      : never
    : never

export type TablesUpdate<
  DefaultSchemaTableNameOrOptions extends
    keyof DefaultSchema['Tables'] | { schema: keyof DatabaseWithoutInternals },
  TableName extends (DefaultSchemaTableNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals
  }
    ? keyof DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions['schema']]['Tables']
    : never) = never,
> = DefaultSchemaTableNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals
}
  ? DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions['schema']]['Tables'][TableName] extends {
      Update: infer U
    }
    ? U
    : never
  : DefaultSchemaTableNameOrOptions extends keyof DefaultSchema['Tables']
    ? DefaultSchema['Tables'][DefaultSchemaTableNameOrOptions] extends {
        Update: infer U
      }
      ? U
      : never
    : never

export type Enums<
  DefaultSchemaEnumNameOrOptions extends
    keyof DefaultSchema['Enums'] | { schema: keyof DatabaseWithoutInternals },
  EnumName extends (DefaultSchemaEnumNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals
  }
    ? keyof DatabaseWithoutInternals[DefaultSchemaEnumNameOrOptions['schema']]['Enums']
    : never) = never,
> = DefaultSchemaEnumNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals
}
  ? DatabaseWithoutInternals[DefaultSchemaEnumNameOrOptions['schema']]['Enums'][EnumName]
  : DefaultSchemaEnumNameOrOptions extends keyof DefaultSchema['Enums']
    ? DefaultSchema['Enums'][DefaultSchemaEnumNameOrOptions]
    : never

export type CompositeTypes<
  PublicCompositeTypeNameOrOptions extends
    | keyof DefaultSchema['CompositeTypes']
    | { schema: keyof DatabaseWithoutInternals },
  CompositeTypeName extends (PublicCompositeTypeNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals
  }
    ? keyof DatabaseWithoutInternals[PublicCompositeTypeNameOrOptions['schema']]['CompositeTypes']
    : never) = never,
> = PublicCompositeTypeNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals
}
  ? DatabaseWithoutInternals[PublicCompositeTypeNameOrOptions['schema']]['CompositeTypes'][CompositeTypeName]
  : PublicCompositeTypeNameOrOptions extends keyof DefaultSchema['CompositeTypes']
    ? DefaultSchema['CompositeTypes'][PublicCompositeTypeNameOrOptions]
    : never

export const Constants = {
  public: {
    Enums: {},
  },
} as const
