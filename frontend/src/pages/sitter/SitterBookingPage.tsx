import { useParams } from 'react-router-dom'
import { useActor } from '../../app/useActor'
import { BookingDetail } from '../../booking/BookingDetail'

/** Booking detail from the sitter's side: accept, decline, check in and out, photo updates. */
export default function SitterBookingPage() {
  const { id = '' } = useParams()
  return <BookingDetail id={id} actor={useActor()} backTo="/sitter" payTo={`/sitter/bookings/${id}`} />
}
