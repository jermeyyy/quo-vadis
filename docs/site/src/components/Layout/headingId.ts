/** The id given to a heading that doesn't set one. The search index links to sections with the same ids. */
export function headingId(text: string): string {
  return text.toLowerCase().replace(/\s+/g, '-').replace(/[^a-z0-9-]/g, '')
}
