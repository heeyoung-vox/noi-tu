/** A word shown as one tile per syllable. Linked tiles carry the accent: the join between two words in the chain. */
export function WordTiles({
  word,
  linkedIn = false,
  linkedOut = false,
  small = false,
}: {
  word: string
  /** The first syllable continues the previous word. */
  linkedIn?: boolean
  /** The last syllable starts the next word. */
  linkedOut?: boolean
  small?: boolean
}) {
  const syllables = word.split(/\s+/).filter(Boolean)
  return (
    <span className={`tiles${small ? ' tiles-small' : ''}`}>
      {syllables.map((syllable, index) => {
        const joined = (linkedIn && index === 0) || (linkedOut && index === syllables.length - 1)
        return (
          <span key={index} className={joined ? 'tile tile-link' : 'tile'}>
            {syllable}
          </span>
        )
      })}
    </span>
  )
}
