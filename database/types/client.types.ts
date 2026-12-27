import type { Database } from './database.types'

// PostgreSQL's catalog does not tell the generator which required RPC
// arguments accept SQL null. Keep overrides separate from generated output.
type Functions = Database['public']['Functions']
type NullableArgs<
  F extends keyof Functions,
  K extends keyof Functions[F]['Args'],
> = Omit<Functions[F], 'Args'> & {
  Args: {
    [P in keyof Functions[F]['Args']]: P extends K
      ? Functions[F]['Args'][P] | null
      : Functions[F]['Args'][P]
  }
}

export type ClientDatabase = Omit<Database, 'public'> & {
  public: Omit<Database['public'], 'Functions'> & {
    Functions: Omit<Functions, 'save_center' | 'save_content'> & {
      save_center: NullableArgs<
        'save_center',
        'p_center_id' | 'p_phone' | 'p_accreditation' | 'p_registry_ref'
      >
      save_content: NullableArgs<'save_content', 'p_item_id'>
    }
  }
}
