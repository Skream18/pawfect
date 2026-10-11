import { useParams } from 'react-router-dom'
import { useActor } from '../../app/useActor'
import { BookingDetail } from '../../booking/BookingDetail'

export default function OwnerBookingPage() {
  const { id = '' } = useParams()
  return <BookingDetail id={id} actor={useActor()} backTo="/owner" payTo={`/owner/bookings/${id}/pay`} />
}
