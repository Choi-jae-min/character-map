// 앱의 모든 아이콘은 Lucide 한 벌로만 쓴다 (docs/DESIGN.md 0장). 크기는 20 또는 16, 색은 옆 글자와 같다(currentColor).
// 새 아이콘이 필요하면 직접 그리지 않고 여기에 한 줄 더한다.
import {
  ArrowUp,
  BookOpen,
  ChartNoAxesColumn,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Download,
  Eye,
  Flag,
  House,
  Image,
  Maximize,
  Minus,
  Moon,
  Pencil,
  Plus,
  Search,
  Star,
  Sun,
  Trash2,
  TriangleAlert,
  Users,
  Waypoints,
  X,
  type LucideIcon,
} from 'lucide-react'

const icon = (Glyph: LucideIcon) =>
  function Icon({ size = 20 }: { size?: 16 | 20 }) {
    return <Glyph size={size} className="ico" aria-hidden="true" />
  }

export const ArrowUpIcon = icon(ArrowUp)
export const BookIcon = icon(BookOpen)
export const ChevronIcon = icon(ChevronDown)
export const CloseIcon = icon(X)
export const DownloadIcon = icon(Download)
export const EditIcon = icon(Pencil)
export const EyeIcon = icon(Eye)
export const FitIcon = icon(Maximize)
export const FlagIcon = icon(Flag)
export const HomeIcon = icon(House)
export const MapIcon = icon(Waypoints)
export const MinusIcon = icon(Minus)
export const MoonIcon = icon(Moon)
export const NextIcon = icon(ChevronRight)
export const PhotoIcon = icon(Image)
export const PlusIcon = icon(Plus)
export const PrevIcon = icon(ChevronLeft)
export const RankIcon = icon(ChartNoAxesColumn)
export const SearchIcon = icon(Search)
export const SunIcon = icon(Sun)
export const TrashIcon = icon(Trash2)
export const UsersIcon = icon(Users)
export const WarnIcon = icon(TriangleAlert)

/** 별표: 켜면 속을 채운다. 색은 그대로 글자색. */
export const StarIcon = ({ on }: { on: boolean }) => <Star size={20} className="ico" aria-hidden="true" fill={on ? 'currentColor' : 'none'} />
